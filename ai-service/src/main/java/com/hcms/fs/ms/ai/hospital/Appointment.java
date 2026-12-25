package com.hcms.fs.ms.ai.hospital;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Appointment(
        Patient patient, Doctor doctor, String appointmentTime, String status, String notes, String doctorComments) {

    public LocalDateTime time() {
        return LocalDateTime.parse(appointmentTime);
    }
}
