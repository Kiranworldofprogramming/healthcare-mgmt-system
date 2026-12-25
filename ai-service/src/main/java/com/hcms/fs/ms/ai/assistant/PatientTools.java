package com.hcms.fs.ms.ai.assistant;

import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.time.ZoneId;

/** Patients can also book for themselves, and only for themselves. */
class PatientTools extends HospitalTools {

    PatientTools(HospitalClient hospital, Caller caller, ZoneId clinicZone) {
        super(hospital, caller, clinicZone);
    }

    @Tool("Prepare an appointment for this patient to confirm. Ask for the day, time and reason first.")
    public String prepareAppointment(
            @P("From findDoctors") String doctorId,
            @P("Clinic time, such as 2026-12-30T10:30") String time,
            @P("Reason for the visit, as the person said it, up to 200 characters") String reason) {
        return proposeAppointment(hospital.ownPatient(caller), doctorId, time, reason);
    }
}
