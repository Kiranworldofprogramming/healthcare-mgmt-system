package com.hcms.fs.ms.pharmacy.prescription;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.store.Entity;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Medicines that a doctor wrote for a patient at an appointment. */
@Document("prescriptions")
public record Prescription(
        @Id String id,
        long version,
        String appointmentId,
        String patientName,
        String patientEmail,
        String doctorName,
        String doctorEmail,
        List<Item> items,
        String advice,
        boolean cancelled,
        Instant createdAt) implements Entity<Prescription> {

    /**
     * One medicine. Its name is copied here, so that later changes to the medicine list do not change what
     * the doctor wrote.
     *
     * @param quantity          units, such as tablets
     * @param supplied          units that were already sold or set aside, so the rest can be sold later
     * @param substituteAllowed the pharmacy may give another brand with the same salt, strength and form
     */
    public record Item(
            String medicineId, String medicine, String genericName, String directions, int days, int quantity,
            int supplied, boolean substituteAllowed) {
    }

    @Override
    public Prescription withVersion(long version) {
        return new Prescription(id, version, appointmentId, patientName, patientEmail, doctorName, doctorEmail,
                items, advice, cancelled, createdAt);
    }

    Prescription cancel() {
        if (items.stream().anyMatch(i -> i.supplied() > 0)) {
            throw AppException.conflict("The pharmacy has already prepared medicines for this prescription");
        }
        return new Prescription(id, version, appointmentId, patientName, patientEmail, doctorName, doctorEmail,
                items, advice, true, createdAt);
    }

    Item item(int index) {
        if (index < 0 || index >= items.size()) {
            throw AppException.invalid("That medicine is not on this prescription");
        }
        return items.get(index);
    }

    /** Counts units as supplied, or not supplied if the quantity is negative. */
    Prescription supply(int index, int quantity) {
        Item item = item(index);
        if (quantity > 0 && cancelled) {
            throw AppException.conflict("This prescription was cancelled");
        }
        int left = item.quantity() - item.supplied();
        if (quantity > left) {
            throw AppException.conflict(
                    "Only " + left + " of " + item.medicine() + " are left on this prescription");
        }
        List<Item> changed = new ArrayList<>(items);
        changed.set(index, new Item(item.medicineId(), item.medicine(), item.genericName(), item.directions(),
                item.days(), item.quantity(), item.supplied() + quantity, item.substituteAllowed()));
        return new Prescription(id, version, appointmentId, patientName, patientEmail, doctorName, doctorEmail,
                List.copyOf(changed), advice, cancelled, createdAt);
    }
}
