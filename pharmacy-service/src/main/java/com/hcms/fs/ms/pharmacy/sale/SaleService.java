package com.hcms.fs.ms.pharmacy.sale;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.Caller;
import com.hcms.fs.ms.pharmacy.client.PatientClient;
import com.hcms.fs.ms.pharmacy.client.PatientClient.Patient;
import com.hcms.fs.ms.pharmacy.client.PaymentClient;
import com.hcms.fs.ms.pharmacy.medicine.Medicine;
import com.hcms.fs.ms.pharmacy.medicine.Medicine.Portion;
import com.hcms.fs.ms.pharmacy.medicine.MedicineService;
import com.hcms.fs.ms.pharmacy.prescription.Prescription;
import com.hcms.fs.ms.pharmacy.prescription.PrescriptionService;
import com.hcms.fs.ms.pharmacy.sale.Sale.Line;
import com.hcms.fs.ms.pharmacy.store.Store;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Sets medicines aside, bills them, and hands them over once they are paid for. */
public class SaleService {

    private static final Logger logger = LoggerFactory.getLogger(SaleService.class);
    // The limits of payment-service, in paise.
    private static final long LEAST = 100;
    private static final long MOST = 50_000_000;

    /** @param item which line of the prescription this is for, or null */
    public record NewLine(String medicineId, int quantity, Integer item) {
    }

    /** @param billed false if payment-service could not be reached, so the bill must be tried again */
    public record Created(Sale sale, boolean billed) {
    }

    private final Store<Sale> sales;
    private final MedicineService medicines;
    private final PrescriptionService prescriptions;
    private final PatientClient patients;
    private final PaymentClient payments;

    public SaleService(
            Store<Sale> sales, MedicineService medicines, PrescriptionService prescriptions,
            PatientClient patients, PaymentClient payments) {
        this.sales = sales;
        this.medicines = medicines;
        this.prescriptions = prescriptions;
        this.patients = patients;
        this.payments = payments;
    }

    /** Everyone's for an admin, otherwise only their own. Newest first. */
    public List<Sale> list(Caller caller) {
        List<Sale> found = caller.isAdmin() ? sales.findAll() : sales.findBy("patientEmail", caller.email());
        return found.stream().sorted(Comparator.comparing(Sale::createdAt).reversed()).toList();
    }

    public Created sellPrescribed(String prescriptionId, List<NewLine> lines, Caller caller) {
        Prescription prescription = prescriptions.find(prescriptionId);
        return reserve(prescription, prescription.patientName(), prescription.patientEmail(), lines, caller);
    }

    /** Sells medicines that need no prescription. */
    public Created sellOverCounter(String patientId, List<NewLine> lines, Caller caller) {
        Patient patient = patients.find(patientId, caller.token());
        return reserve(null, patient.name(), patient.email(), lines, caller);
    }

    /** Creates the sale's bill. Safe to repeat: payment-service keeps one bill for each sale. */
    public Sale bill(String id, Caller caller) {
        Sale sale = find(id);
        sale.requireReserved();
        payments.createBill(sale, caller.token());
        return sale;
    }

    public Sale handOver(String id, Caller caller) {
        Sale sale = find(id);
        sale.requireReserved();
        if (!payments.isPaid(id, caller.token())) {
            throw AppException.conflict("This order has not been paid for yet");
        }
        String month = medicines.month();
        sale.lines().stream()
                .filter(line -> line.portions().stream().anyMatch(p -> p.expiry().compareTo(month) < 0))
                .findFirst()
                .ifPresent(line -> {
                    throw AppException.conflict(line.medicine() + " has expired since it was set aside. "
                            + "Do not hand it over.");
                });
        return sales.update(id, s -> s.handOver(caller.username()));
    }

    /** Cancels an unpaid sale and its bill, and puts the medicines back. */
    public Sale cancel(String id, Caller caller) {
        find(id).requireReserved();
        payments.cancelBill(id, caller.token());
        // Only one of two people who press this at once gets past here, so the stock goes back once.
        Sale sale = sales.update(id, Sale::cancel);
        for (Line line : sale.lines()) {
            medicines.putBack(line.medicineId(), line.portions());
            if (line.item() != null) {
                prescriptions.supply(sale.prescriptionId(), line.item(), -line.quantity());
            }
        }
        return sale;
    }

    private Created reserve(
            Prescription prescription, String patientName, String patientEmail, List<NewLine> wanted,
            Caller caller) {
        List<Medicine> found = new ArrayList<>();
        for (NewLine line : wanted) {
            Medicine medicine = medicines.findActive(line.medicineId());
            if (prescription != null && line.item() != null) {
                prescriptions.requireMatch(prescription, line.item(), medicine);
            } else if (medicine.prescriptionOnly()) {
                throw AppException.conflict(medicine.label() + " can only be sold on a prescription");
            }
            found.add(medicine);
        }

        Sale sale;
        // MongoDB saves each record separately, so a failure half way must undo the earlier steps.
        Deque<Runnable> undo = new ArrayDeque<>();
        try {
            List<Line> lines = new ArrayList<>();
            for (int i = 0; i < wanted.size(); i++) {
                NewLine line = wanted.get(i);
                Medicine medicine = found.get(i);
                Integer item = prescription == null ? null : line.item();
                if (item != null) {
                    prescriptions.supply(prescription.id(), item, line.quantity());
                    undo.push(() -> prescriptions.supply(prescription.id(), item, -line.quantity()));
                }
                List<Portion> portions = medicines.take(medicine.id(), line.quantity());
                undo.push(() -> medicines.putBack(medicine.id(), portions));
                lines.add(new Line(medicine.id(), medicine.label(), item, line.quantity(),
                        medicine.cost(portions), portions));
            }
            long total = lines.stream().mapToLong(Line::amount).sum();
            if (total < LEAST || total > MOST) {
                throw AppException.invalid("An order must cost from 1 rupee to 5,00,000 rupees");
            }
            sale = new Sale(UUID.randomUUID().toString(), 0, prescription == null ? null : prescription.id(),
                    patientName, patientEmail, prescription == null ? null : prescription.doctorName(), lines,
                    total, SaleStatus.RESERVED, caller.username(), Instant.now(), null, null);
            sales.insert(sale);
        } catch (RuntimeException e) {
            undo.forEach(Runnable::run);
            throw e;
        }

        try {
            payments.createBill(sale, caller.token());
            return new Created(sale, true);
        } catch (AppException e) {
            logger.warn("Sale {} was saved, but its bill was not created: {}", sale.id(), e.getMessage());
            return new Created(sale, false);
        }
    }

    private Sale find(String id) {
        return sales.findById(id).orElseThrow(() -> AppException.notFound("Order"));
    }
}
