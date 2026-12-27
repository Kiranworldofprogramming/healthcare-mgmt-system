package com.hcms.fs.ms.ai.assistant;

import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import com.hcms.fs.ms.ai.hospital.MonthlyPayments;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.TreeMap;

/** Admins can also see payment totals, and prepare new doctors and appointments for any patient. */
class AdminTools extends HospitalTools {

    AdminTools(HospitalClient hospital, Caller caller, ZoneId clinicZone) {
        super(hospital, caller, clinicZone);
    }

    record PatientInfo(String id, String name, int age) {
    }

    @Tool("Look up patients by name, to get the id needed to book an appointment for them.")
    public List<PatientInfo> findPatients(@P("Part of the patient's name") String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }
        return hospital.patients(caller).stream()
                .filter(p -> matches(name, p.fullName()))
                .limit(10)
                .map(p -> new PatientInfo(p.id(), p.fullName(), p.age()))
                .toList();
    }

    @Tool("Get the total that all patients together paid in one calendar month, already added up. It counts bills "
            + "by the date they were paid, and leaves out unpaid and cancelled ones.")
    public String totalPayments(
            @P("Year and month, such as 2026-12. If no year was given, use the latest such month that has started")
            String month) {
        YearMonth asked;
        try {
            asked = YearMonth.parse(month);
        } catch (DateTimeParseException | NullPointerException e) {
            return "The month must look like 2026-12.";
        }
        YearMonth current = YearMonth.from(now());
        if (asked.isAfter(current)) {
            return "That month has not started yet.";
        }
        MonthlyPayments paid = hospital.payments(asked, caller);
        // In rupees and as text, so that the AI has nothing to convert or add up.
        StringBuilder answer = new StringBuilder("Total paid in %s%s: %s. Number of payments: %d.".formatted(
                asked, asked.equals(current) ? " so far" : "", money(paid.total(), paid.currency()), paid.payments()));
        new TreeMap<>(paid.byMethod()).forEach((method, amount) ->
                answer.append(" %s: %s.".formatted(method, money(amount, paid.currency()))));
        if (paid.testAmount() > 0) {
            answer.append(" Tell the admin that %s of the total was paid in demo mode, so that money was not received."
                    .formatted(money(paid.testAmount(), paid.currency())));
        }
        return answer.toString();
    }

    private static String money(long paise, String currency) {
        return currency + " " + BigDecimal.valueOf(paise, 2).toPlainString();
    }

    @Tool("Prepare an appointment for a patient, for the admin to confirm. Get the ids from findPatients and "
            + "findDoctors. If several patients match, ask which one.")
    public String prepareAppointment(
            @P("From findPatients") String patientId,
            @P("From findDoctors") String doctorId,
            @P("Clinic time, such as 2026-12-30T10:30") String time,
            @P("Reason for the visit, up to 200 characters") String reason) {
        var patient = hospital.patients(caller).stream().filter(p -> p.id().equals(patientId)).findFirst();
        return proposeAppointment(patient, doctorId, time, reason);
    }

    @Tool("Prepare a new doctor for the admin to confirm. Only use details that the admin gave. Ask for "
            + "anything missing; never make it up.")
    public String prepareNewDoctor(
            @P("Up to 15 characters") String firstName,
            @P("Up to 15 characters") String lastName,
            String email,
            String phone,
            String speciality,
            int yearsOfExperience) {
        if (isMissing(firstName, 15) || isMissing(lastName, 15)) {
            return "The first and last name must each be 1 to 15 characters. Ask for them.";
        }
        if (isMissing(email, 50) || !email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            return "That email address is not valid. Ask for the right one.";
        }
        if (isMissing(phone, 30) || isMissing(speciality, 200)) {
            return "The phone number and speciality are both needed. Ask for them.";
        }
        if (yearsOfExperience < 0 || yearsOfExperience > 80) {
            return "The years of experience must be from 0 to 80. Ask for them.";
        }
        String address = email.trim().toLowerCase();
        if (hospital.doctors(caller).stream().anyMatch(d -> address.equalsIgnoreCase(d.email()))) {
            return "A doctor with this email already exists.";
        }
        return propose(new Proposal.NewDoctor(new Proposal.NewDoctor.Details(
                firstName.trim(), lastName.trim(), address, phone.trim(), speciality.trim(),
                yearsOfExperience, "AVAILABLE")));
    }
}
