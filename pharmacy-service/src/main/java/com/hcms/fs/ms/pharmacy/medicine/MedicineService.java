package com.hcms.fs.ms.pharmacy.medicine;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.medicine.Medicine.Portion;
import com.hcms.fs.ms.pharmacy.store.Store;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** The list of medicines and how many are left. */
public class MedicineService {

    public record Details(
            String name, String genericName, String strength, Form form, int packSize, String manufacturer,
            boolean prescriptionOnly, int reorderLevel, boolean active) {
    }

    private final Store<Medicine> medicines;
    private final ZoneId clinicZone;

    public MedicineService(Store<Medicine> medicines, ZoneId clinicZone) {
        this.medicines = medicines;
        this.clinicZone = clinicZone;
    }

    /** This month at the clinic, such as 2026-12. */
    public String month() {
        return YearMonth.now(clinicZone).toString();
    }

    /** In order of name. */
    public List<Medicine> list(boolean includeStopped) {
        return medicines.findAll().stream()
                .filter(m -> includeStopped || m.active())
                .sorted(Comparator.comparing(Medicine::label, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public Medicine find(String id) {
        return medicines.findById(id).orElseThrow(() -> AppException.notFound("Medicine"));
    }

    /** Finds a medicine that is still sold. */
    public Medicine findActive(String id) {
        Medicine medicine = find(id);
        if (!medicine.active()) {
            throw AppException.conflict(medicine.label() + " is no longer sold here");
        }
        return medicine;
    }

    public Medicine add(Details details) {
        Medicine medicine = build(UUID.randomUUID().toString(), details, List.of());
        requireUnique(medicine);
        medicines.insert(medicine);
        return medicine;
    }

    public Medicine edit(String id, Details details) {
        requireUnique(build(id, details, List.of()));
        return medicines.update(id, current -> {
            boolean hasStock = current.batches().stream().anyMatch(b -> b.quantity() > 0);
            if (hasStock && current.packSize() != details.packSize()) {
                // The MRP is for a whole pack, so this would change the price of every tablet in stock.
                throw AppException.conflict(
                        "The pack size cannot change while there is stock. Add this pack as a new medicine.");
            }
            return build(id, details, current.batches());
        });
    }

    /** Adds stock. More of a batch that is already here joins it. */
    public Medicine receive(String id, String number, String expiry, long mrp, int quantity) {
        if (expiry.compareTo(month()) < 0) {
            throw AppException.invalid("This batch has already expired");
        }
        return medicines.update(id, medicine -> {
            List<Batch> batches = new ArrayList<>(medicine.batches());
            for (int i = 0; i < batches.size(); i++) {
                Batch batch = batches.get(i);
                if (batch.number().equalsIgnoreCase(number)) {
                    if (!batch.expiry().equals(expiry) || batch.mrp() != mrp) {
                        throw AppException.conflict("Batch " + batch.number()
                                + " is already here with another expiry or MRP. Check the pack.");
                    }
                    batches.set(i, batch.add(quantity));
                    return medicine.withBatches(batches);
                }
            }
            batches.add(new Batch(UUID.randomUUID().toString(), number, expiry, mrp, quantity));
            return medicine.withBatches(batches);
        });
    }

    /** Takes out stock that was damaged, lost or has expired. */
    public Medicine remove(String id, String batchId, int quantity) {
        return medicines.update(id, medicine -> {
            Batch batch = medicine.batches().stream()
                    .filter(b -> b.id().equals(batchId))
                    .findFirst()
                    .orElseThrow(() -> AppException.notFound("Batch"));
            if (quantity > batch.quantity()) {
                throw AppException.conflict("Only " + batch.quantity() + " are left in this batch");
            }
            return medicine.take(List.of(new Portion(batchId, null, null, 0, quantity)));
        });
    }

    /** Takes units for a sale and returns which batches they came from. */
    public List<Portion> take(String id, int quantity) {
        var chosen = new AtomicReference<List<Portion>>();
        medicines.update(id, medicine -> {
            chosen.set(medicine.choose(quantity, month()));
            return medicine.take(chosen.get());
        });
        return chosen.get();
    }

    public void putBack(String id, List<Portion> portions) {
        medicines.update(id, medicine -> medicine.putBack(portions));
    }

    private void requireUnique(Medicine medicine) {
        boolean exists = medicines.findAll().stream().anyMatch(other -> !other.id().equals(medicine.id())
                && other.isEquivalentTo(medicine)
                && other.name().equalsIgnoreCase(medicine.name())
                && other.packSize() == medicine.packSize());
        if (exists) {
            throw AppException.conflict("This medicine is already in the list");
        }
    }

    private static Medicine build(String id, Details d, List<Batch> batches) {
        return new Medicine(id, 0, d.name().trim(), d.genericName().trim(), d.strength().trim(), d.form(),
                d.packSize(), d.manufacturer().trim(), d.prescriptionOnly(), d.reorderLevel(), d.active(),
                batches);
    }
}
