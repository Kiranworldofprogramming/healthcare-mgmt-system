package com.hcms.fs.ms.ai.assistant;

import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.time.ZoneId;
import java.util.List;

/** Admins can also prepare new doctors, and appointments for any patient. */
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
