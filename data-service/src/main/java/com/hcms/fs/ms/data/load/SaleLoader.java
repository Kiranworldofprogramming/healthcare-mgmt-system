package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.optional;
import static com.hcms.fs.ms.data.load.Loader.Column.required;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.hcms.fs.ms.data.file.BadFileException;
import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Medicine;
import com.hcms.fs.ms.data.model.Medicine.Batch;
import com.hcms.fs.ms.data.model.Patient;
import com.hcms.fs.ms.data.model.Payment;
import com.hcms.fs.ms.data.model.PaymentMethod;
import com.hcms.fs.ms.data.model.PaymentStatus;
import com.hcms.fs.ms.data.model.Prescription;
import com.hcms.fs.ms.data.model.Sale;
import com.hcms.fs.ms.data.model.Sale.Line;
import com.hcms.fs.ms.data.model.Sale.Portion;
import com.hcms.fs.ms.data.model.SaleStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Medicines that were sold or set aside. Like pharmacy-service, this also takes them out of stock, counts
 * them on the prescription and adds the bill.
 */
@Component
@Order(9)
public class SaleLoader implements Loader {

    private static final int MAX_DESCRIPTION = 200;
    private static final long MOST_PAISE = 50_000_000;

    private record Planned(Sale sale, Payment bill) {
    }

    private final Records records;
    private final MongoTemplate mongo;
    private final Clock clock;

    public SaleLoader(Records records, MongoTemplate mongo, Clock clock) {
        this.records = records;
        this.mongo = mongo;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "sales";
    }

    @Override
    public String about() {
        return "Pharmacy orders, one row for each medicine. Rows with the same ref become one order. "
                + "This also takes the stock and adds the bill.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("ref", "Any name you choose, such as S001"),
                optional("appointmentRef", "The appointment that the prescription is from"),
                optional("patientEmail", "Only for an order without a prescription"),
                required("medicine", "Its name and strength. It must be the one on the prescription"),
                required("quantity", "In units, such as tablets"),
                required("status", "RESERVED, HANDED_OVER or CANCELLED"),
                optional("paymentMethod", "CARD, UPI or CASH, or blank if it is not paid. HANDED_OVER must be paid"),
                required("soldAt", "Such as TODAY-3 11:30"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var medicines = new Records.Medicines(records);
        var patients = records.by(Patient.class, Patient::email);
        var prescriptions = records.by(Prescription.class, Prescription::id);
        var existing = records.by(Sale.class, Sale::id);
        // What earlier orders in this file leave over.
        Map<String, Integer> stockLeft = new HashMap<>();
        Map<String, Integer> prescribedLeft = new HashMap<>();

        List<Planned> planned = new ArrayList<>();
        int skipped = 0;
        for (var group : file.rowsBy("ref", 30).entrySet()) {
            List<Row> rows = group.getValue();
            Row first = rows.get(0);
            String id = Loader.idFor("sale", group.getKey());
            if (existing.containsKey(id)) {
                skipped++;
                continue;
            }
            DataFile.requireSame(rows, "appointmentRef", "patientEmail", "status", "paymentMethod", "soldAt");
            SaleStatus status = first.choice("status", SaleStatus.class);
            PaymentMethod method =
                    first.isBlank("paymentMethod") ? null : first.choice("paymentMethod", PaymentMethod.class);
            var time = first.pastTime("soldAt");
            if (status == SaleStatus.HANDED_OVER && first.isBlank("paymentMethod")) {
                first.problem("paymentMethod", "must be filled in, because medicines are paid before they are given");
            }
            if (status == SaleStatus.CANCELLED && !first.isBlank("paymentMethod")) {
                first.problem("paymentMethod", "must be blank, because a paid order cannot be cancelled");
            }

            Prescription prescription = null;
            Patient patient = null;
            if (first.isBlank("appointmentRef") == first.isBlank("patientEmail")) {
                first.problem("fill in either appointmentRef or patientEmail, not both");
            } else if (first.isBlank("appointmentRef")) {
                String email = first.email("patientEmail");
                patient = email == null ? null : patients.get(email);
                if (email != null && patient == null) {
                    first.problem("patientEmail", "there is no patient with this email. Load patients first");
                }
            } else {
                String ref = first.text("appointmentRef", 30);
                prescription = ref == null ? null : prescriptions.get(Loader.idFor("prescription", ref));
                if (ref != null && prescription == null) {
                    first.problem("appointmentRef",
                            "no prescription was loaded for this appointment. Load prescriptions first");
                } else if (prescription != null && prescription.cancelled()) {
                    first.problem("appointmentRef", "this prescription was cancelled");
                }
            }

            boolean takesStock = status != SaleStatus.CANCELLED;
            var unique = new DataFile.Unique();
            List<Line> lines = new ArrayList<>();
            for (Row row : rows) {
                Medicine medicine = medicines.find(row, "medicine");
                Integer quantity = row.integer("quantity", 1, 2000);
                if (!row.ok()) {
                    continue;
                }
                unique.check(row, "medicine", medicine.id());
                Integer item = null;
                if (prescription != null) {
                    item = itemFor(prescription, medicine);
                    if (item == null) {
                        row.problem("medicine", "is not on this prescription");
                        continue;
                    }
                    var prescribed = prescription.items().get(item);
                    String key = itemKey(prescription.id(), item);
                    int left = prescribedLeft.getOrDefault(key, prescribed.quantity() - prescribed.supplied());
                    if (quantity > left) {
                        row.problem("quantity", "only " + left + " are left on this prescription");
                        continue;
                    }
                    if (takesStock) {
                        prescribedLeft.put(key, left - quantity);
                    }
                } else if (medicine.prescriptionOnly()) {
                    row.problem("medicine", "can only be sold on a prescription");
                    continue;
                }
                if (!medicine.active()) {
                    row.problem("medicine", "is no longer sold");
                    continue;
                }
                List<Portion> portions = choose(row, medicine, quantity, stockLeft, takesStock);
                // As in pharmacy-service: rounded down, so part of a pack never costs more than its MRP.
                long amount = portions.stream()
                        .mapToLong(p -> p.mrp() * p.quantity() / medicine.packSize()).sum();
                lines.add(new Line(medicine.id(), medicine.label(), item, quantity, amount, portions));
            }

            long total = lines.stream().mapToLong(Line::amount).sum();
            if (rows.stream().allMatch(Row::ok) && (total < 100 || total > MOST_PAISE)) {
                first.problem("ref", "an order must cost from 1 to 500000 rupees");
            }
            if (!rows.stream().allMatch(Row::ok)) {
                continue;
            }
            Instant soldAt = time.atZone(clock.getZone()).toInstant();
            boolean handedOver = status == SaleStatus.HANDED_OVER;
            var sale = new Sale(id, 0, prescription == null ? null : prescription.id(),
                    prescription == null ? patient.name() : prescription.patientName(),
                    prescription == null ? patient.email() : prescription.patientEmail(),
                    prescription == null ? null : prescription.doctorName(), lines, total, status, admin, soldAt,
                    handedOver ? admin : null, handedOver ? soldAt : null);
            planned.add(new Planned(sale, bill(sale, method, admin)));
        }
        file.requireValid();
        planned.forEach(this::save);
        return new Loaded(planned.size(), skipped);
    }

    private static Payment bill(Sale sale, PaymentMethod method, String admin) {
        String items = "Medicines: " + sale.lines().stream()
                .map(line -> line.quantity() + " x " + line.medicine())
                .collect(Collectors.joining(", "));
        PaymentStatus status = sale.status() == SaleStatus.CANCELLED ? PaymentStatus.CANCELLED
                : method == null ? PaymentStatus.PENDING : PaymentStatus.PAID;
        return Payment.of(Loader.idFor("salePayment", sale.id()),
                new Payment.Subject(
                        null, sale.id(), null, sale.patientName(), sale.patientEmail(), sale.doctorName()),
                items.length() <= MAX_DESCRIPTION ? items : items.substring(0, MAX_DESCRIPTION - 3) + "...",
                sale.total(), status, method, admin, sale.createdAt());
    }

    /** Uses the batches that expire first, and reports it if there is not enough. */
    private List<Portion> choose(
            Row row, Medicine medicine, int quantity, Map<String, Integer> stockLeft, boolean takesStock) {
        String month = YearMonth.now(clock).toString();
        List<Portion> portions = new ArrayList<>();
        int needed = quantity;
        for (Batch batch : medicine.batches().stream().sorted(Comparator.comparing(Batch::expiry)).toList()) {
            int left = stockLeft.getOrDefault(batch.id(), batch.quantity());
            int taken = Math.min(needed, left);
            if (taken <= 0 || batch.expiry().compareTo(month) < 0) {
                continue;
            }
            portions.add(new Portion(batch.id(), batch.number(), batch.expiry(), batch.mrp(), taken));
            needed -= taken;
            if (takesStock) {
                stockLeft.put(batch.id(), left - taken);
            }
        }
        if (needed > 0) {
            row.problem("quantity", "only " + (quantity - needed) + " are in stock. Load stock first");
        }
        return portions;
    }

    /** MongoDB saves each record separately, so a failure half way undoes the earlier steps. */
    private void save(Planned plan) {
        Sale sale = plan.sale();
        Deque<Runnable> undo = new ArrayDeque<>();
        try {
            if (sale.status() != SaleStatus.CANCELLED) {
                for (Line line : sale.lines()) {
                    for (Portion portion : line.portions()) {
                        addStock(line.medicineId(), portion, -portion.quantity());
                        undo.push(() -> addStock(line.medicineId(), portion, portion.quantity()));
                    }
                    if (line.item() != null) {
                        supply(sale.prescriptionId(), line.item(), line.quantity());
                        undo.push(() -> supply(sale.prescriptionId(), line.item(), -line.quantity()));
                    }
                }
            }
            mongo.insert(plan.bill());
            undo.push(() -> mongo.remove(plan.bill()));
            mongo.insert(sale);
        } catch (RuntimeException e) {
            undo.forEach(Runnable::run);
            throw e;
        }
    }

    private void addStock(String medicineId, Portion portion, int change) {
        var enough = where("_id").is(portion.batchId()).and("quantity").gte(-change);
        var result = mongo.updateFirst(
                query(where("_id").is(medicineId).and("batches").elemMatch(enough)),
                new Update().inc("batches.$.quantity", change).inc("version", 1), Medicine.class);
        if (result.getMatchedCount() == 0) {
            throw changed();
        }
    }

    private void supply(String prescriptionId, int item, int quantity) {
        var result = mongo.updateFirst(
                query(where("_id").is(prescriptionId).and("cancelled").is(false)),
                new Update().inc("items." + item + ".supplied", quantity).inc("version", 1), Prescription.class);
        if (result.getMatchedCount() == 0) {
            throw changed();
        }
    }

    private static BadFileException changed() {
        return new BadFileException("Someone changed the stock or a prescription while this was loading. "
                + "Upload the file again. Orders that were already added will be skipped.");
    }

    private static Integer itemFor(Prescription prescription, Medicine medicine) {
        for (int i = 0; i < prescription.items().size(); i++) {
            if (prescription.items().get(i).medicineId().equals(medicine.id())) {
                return i;
            }
        }
        return null;
    }

    private static String itemKey(String prescriptionId, int item) {
        return prescriptionId + "/" + item;
    }
}
