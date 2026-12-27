package com.hcms.fs.ms.data.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in pharmacy-service. */
@Document("medicine_sales")
public record Sale(
        @Id String id, long version, String prescriptionId, String patientName, String patientEmail,
        String doctorName, List<Line> lines, long total, SaleStatus status, String createdBy,
        Instant createdAt, String handedOverBy, Instant handedOverAt) {

    public record Line(
            String medicineId, String medicine, Integer item, int quantity, long amount,
            List<Portion> portions) {
    }

    /** Units taken from one batch. */
    public record Portion(String batchId, String batchNumber, String expiry, long mrp, int quantity) {
    }
}
