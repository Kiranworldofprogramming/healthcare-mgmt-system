package com.hcms.fs.ms.pharmacy.sale;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.medicine.Medicine.Portion;
import com.hcms.fs.ms.pharmacy.store.Entity;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Medicines for one patient. How it was paid is kept by payment-service.
 *
 * @param prescriptionId null for a sale without a prescription
 * @param total          in paise
 */
@Document("medicine_sales")
public record Sale(
        @Id String id,
        long version,
        String prescriptionId,
        String patientName,
        String patientEmail,
        String doctorName,
        List<Line> lines,
        long total,
        SaleStatus status,
        String createdBy,
        Instant createdAt,
        String handedOverBy,
        Instant handedOverAt) implements Entity<Sale> {

    /** @param item which line of the prescription this is for, counting from 0, or null */
    public record Line(
            String medicineId, String medicine, Integer item, int quantity, long amount, List<Portion> portions) {
    }

    @Override
    public Sale withVersion(long version) {
        return new Sale(id, version, prescriptionId, patientName, patientEmail, doctorName, lines, total,
                status, createdBy, createdAt, handedOverBy, handedOverAt);
    }

    Sale handOver(String by) {
        requireReserved();
        return new Sale(id, version, prescriptionId, patientName, patientEmail, doctorName, lines, total,
                SaleStatus.HANDED_OVER, createdBy, createdAt, by, Instant.now());
    }

    Sale cancel() {
        requireReserved();
        return new Sale(id, version, prescriptionId, patientName, patientEmail, doctorName, lines, total,
                SaleStatus.CANCELLED, createdBy, createdAt, null, null);
    }

    void requireReserved() {
        if (status != SaleStatus.RESERVED) {
            throw AppException.conflict(status == SaleStatus.CANCELLED
                    ? "This order was cancelled"
                    : "These medicines were already handed over");
        }
    }
}
