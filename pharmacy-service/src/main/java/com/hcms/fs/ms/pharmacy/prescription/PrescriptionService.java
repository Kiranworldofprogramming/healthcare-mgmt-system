package com.hcms.fs.ms.pharmacy.prescription;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.Caller;
import com.hcms.fs.ms.pharmacy.client.AppointmentClient;
import com.hcms.fs.ms.pharmacy.client.AppointmentClient.Appointment;
import com.hcms.fs.ms.pharmacy.medicine.Medicine;
import com.hcms.fs.ms.pharmacy.medicine.MedicineService;
import com.hcms.fs.ms.pharmacy.prescription.Prescription.Item;
import com.hcms.fs.ms.pharmacy.store.Store;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class PrescriptionService {

    public record NewItem(
            String medicineId, String directions, int days, int quantity, boolean substituteAllowed) {
    }

    private static final Set<String> CAN_PRESCRIBE = Set.of("CONFIRMED", "COMPLETED");

    private final Store<Prescription> prescriptions;
    private final MedicineService medicines;
    private final AppointmentClient appointments;

    public PrescriptionService(
            Store<Prescription> prescriptions, MedicineService medicines, AppointmentClient appointments) {
        this.prescriptions = prescriptions;
        this.medicines = medicines;
        this.appointments = appointments;
    }

    /** Everyone's for an admin, otherwise only their own. Newest first. */
    public List<Prescription> list(Caller caller) {
        List<Prescription> found = switch (caller.role()) {
            case ROLE_ADMIN -> prescriptions.findAll();
            case ROLE_DOCTOR -> prescriptions.findBy("doctorEmail", caller.email());
            case ROLE_PATIENT -> prescriptions.findBy("patientEmail", caller.email());
        };
        return found.stream().sorted(Comparator.comparing(Prescription::createdAt).reversed()).toList();
    }

    /** Doctors can only prescribe at their own appointments. */
    public Prescription write(
            String doctorId, String appointmentId, List<NewItem> items, String advice, Caller caller) {
        Appointment appointment = appointments.find(doctorId, appointmentId, caller.token())
                .filter(a -> a.doctorEmail().equalsIgnoreCase(caller.email()))
                .orElseThrow(() -> AppException.notFound("Appointment"));
        if (!CAN_PRESCRIBE.contains(appointment.status())) {
            throw AppException.conflict("Confirm the appointment before you prescribe");
        }
        if (items.stream().map(NewItem::medicineId).distinct().count() < items.size()) {
            throw AppException.invalid("Each medicine can be listed only once");
        }
        Prescription prescription = new Prescription(
                UUID.randomUUID().toString(), 0, appointmentId, appointment.patientName(),
                appointment.patientEmail(), appointment.doctorName(), caller.email(),
                items.stream().map(this::toItem).toList(), advice.trim(), false, Instant.now());
        prescriptions.insert(prescription);
        return prescription;
    }

    public Prescription cancel(String id, Caller caller) {
        prescriptions.findById(id)
                .filter(p -> p.doctorEmail().equals(caller.email()))
                .orElseThrow(() -> AppException.notFound("Prescription"));
        return prescriptions.update(id, Prescription::cancel);
    }

    public Prescription find(String id) {
        return prescriptions.findById(id).orElseThrow(() -> AppException.notFound("Prescription"));
    }

    /** Stops the pharmacy from giving something other than what the doctor wrote. */
    public void requireMatch(Prescription prescription, int index, Medicine given) {
        Item item = prescription.item(index);
        if (given.id().equals(item.medicineId())) {
            return;
        }
        if (!item.substituteAllowed()) {
            throw AppException.conflict("The doctor did not allow another brand for " + item.medicine());
        }
        if (!medicines.find(item.medicineId()).isEquivalentTo(given)) {
            throw AppException.conflict(given.label() + " is not the same medicine as " + item.medicine());
        }
    }

    /** Counts units as supplied, so that one prescription cannot be used twice. */
    public void supply(String id, int index, int quantity) {
        prescriptions.update(id, p -> p.supply(index, quantity));
    }

    private Item toItem(NewItem item) {
        Medicine medicine = medicines.findActive(item.medicineId());
        return new Item(medicine.id(), medicine.label(), medicine.genericName(), item.directions().trim(),
                item.days(), item.quantity(), 0, item.substituteAllowed());
    }
}
