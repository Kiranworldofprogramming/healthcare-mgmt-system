package com.hcms.fs.ms.data.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in pharmacy-service. */
@Document("prescriptions")
public record Prescription(
        @Id String id, long version, String appointmentId, String patientName, String patientEmail,
        String doctorName, String doctorEmail, List<Item> items, String advice, boolean cancelled,
        Instant createdAt) {

    public record Item(
            String medicineId, String medicine, String genericName, String directions, int days, int quantity,
            int supplied, boolean substituteAllowed) {
    }
}
