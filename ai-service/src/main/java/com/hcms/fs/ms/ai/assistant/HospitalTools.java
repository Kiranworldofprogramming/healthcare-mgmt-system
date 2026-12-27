package com.hcms.fs.ms.ai.assistant;

import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.Caller.Role;
import com.hcms.fs.ms.ai.hospital.Appointment;
import com.hcms.fs.ms.ai.hospital.Doctor;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import com.hcms.fs.ms.ai.hospital.Patient;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What the assistant can do for anyone who is signed in. AdminTools and PatientTools add to it.
 * One object serves one request, and collects what the person should confirm.
 */
class HospitalTools {

    private static final int MOST_DOCTORS = 30;
    private static final int MOST_APPOINTMENTS = 50;

    protected final HospitalClient hospital;
    protected final Caller caller;
    private final ZoneId clinicZone;
    private final List<Proposal> proposals = new ArrayList<>();

    HospitalTools(HospitalClient hospital, Caller caller, ZoneId clinicZone) {
        this.hospital = hospital;
        this.caller = caller;
        this.clinicZone = clinicZone;
    }

    /** What the AI sees of a doctor. The contact details are only for admins. */
    record DoctorInfo(
            String id, String name, String speciality, int yearsOfExperience, String status, String email, String phone) {
    }

    record AppointmentInfo(
            String time, String status, String patient, String doctor, String reason, String doctorNotes) {
    }

    @Tool("Look up doctors by name or speciality. Leave search empty to list all of them. If nothing matches, "
            + "list all doctors and pick the closest speciality.")
    public List<DoctorInfo> findDoctors(@P(value = "Part of a name or speciality", defaultValue = "") String search) {
        boolean showContact = caller.role() == Role.ROLE_ADMIN;
        return hospital.doctors(caller).stream()
                .filter(d -> matches(search, d.fullName() + " " + d.speciality()))
                .limit(MOST_DOCTORS)
                .map(d -> new DoctorInfo(
                        d.id(), "Dr. " + d.fullName(), d.speciality(), d.yearsOfExperience(), statusOf(d),
                        showContact ? d.email() : null, showContact ? d.phone() : null))
                .toList();
    }

    @Tool("List the appointments this person may see: their own, or everyone's for an admin.")
    public List<AppointmentInfo> listAppointments(
            @P(value = "False to include past appointments", defaultValue = "true") boolean upcomingOnly) {
        LocalDateTime now = now();
        List<AppointmentInfo> found = hospital.appointments(caller).stream()
                .filter(a -> !upcomingOnly || !a.time().isBefore(now))
                .map(HospitalTools::describe)
                .toList();
        // They are in order of time, so this keeps the latest ones.
        return found.subList(Math.max(0, found.size() - MOST_APPOINTMENTS), found.size());
    }

    List<Proposal> proposals() {
        return proposals;
    }

    /** Puts a proposal in front of the person, and tells the AI so. */
    protected String propose(Proposal proposal) {
        proposals.add(proposal);
        return "Shown to the person on a card. It is NOT saved yet. Ask them to check it and confirm.";
    }

    protected String proposeAppointment(Optional<Patient> patient, String doctorId, String time, String reason) {
        if (patient.isEmpty()) {
            return "The patient was not found.";
        }
        Optional<Doctor> doctor =
                hospital.doctors(caller).stream().filter(d -> d.id().equals(doctorId)).findFirst();
        if (doctor.isEmpty()) {
            return "There is no doctor with that id. Use findDoctors first.";
        }
        if (!doctor.get().isAvailable()) {
            return "Dr. " + doctor.get().fullName() + " is not taking appointments. Offer another doctor.";
        }
        LocalDateTime when;
        try {
            when = LocalDateTime.parse(time);
        } catch (DateTimeParseException | NullPointerException e) {
            return "The time must look like 2026-12-30T10:30.";
        }
        if (!when.isAfter(now())) {
            return "That time has passed. Ask for a later one.";
        }
        if (isMissing(reason, 200)) {
            return "The reason must be 1 to 200 characters. Ask for it.";
        }
        return propose(new Proposal.NewAppointment(
                patient.get().id(), patient.get().fullName(), doctorId, doctor.get().fullName(),
                doctor.get().speciality(), when.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")),
                reason.trim()));
    }

    protected static boolean matches(String search, String text) {
        String[] words = (search == null ? "" : search).toLowerCase().replaceFirst("^dr\\.?\\s+", "").trim().split("\\s+");
        String lower = text.toLowerCase();
        for (String word : words) {
            if (!lower.contains(word)) {
                return false;
            }
        }
        return true;
    }

    protected static boolean isMissing(String text, int max) {
        return text == null || text.isBlank() || text.trim().length() > max;
    }

    protected LocalDateTime now() {
        return LocalDateTime.now(clinicZone);
    }

    private static String statusOf(Doctor doctor) {
        return switch (doctor.status()) {
            case "AVAILABLE" -> "taking appointments";
            case "NOT_AVAILABLE" -> "away";
            default -> "left the hospital";
        };
    }

    private static AppointmentInfo describe(Appointment a) {
        return new AppointmentInfo(
                a.appointmentTime(), a.status(), a.patient().fullName(), "Dr. " + a.doctor().fullName(),
                a.notes(), a.doctorComments());
    }
}
