package com.hcms.fs.ms.data.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in appointment-service, which keeps copies of the patient and doctor. */
@Document("appointments")
public record Appointment(
        @Id String id, Patient patient, Doctor doctor, LocalDateTime appointmentTime,
        AppointmentStatus status, String notes, String doctorComments) {
}
