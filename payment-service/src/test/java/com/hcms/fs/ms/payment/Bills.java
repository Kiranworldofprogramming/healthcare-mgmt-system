package com.hcms.fs.ms.payment;

import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import com.hcms.fs.ms.payment.model.PaymentStatus;
import java.time.Instant;

/** Makes bills for tests. */
class Bills {

    static Payment medicineBill(String id, String saleId) {
        return new Payment(id, null, null, saleId, saleId, null, "Jane Smith", "jane@example.com", null, "Medicines",
                12_000, "INR", PaymentStatus.PENDING, null, null, null, null, null, null, false, false,
                Instant.parse("2026-11-01T00:00:00Z"), null);
    }

    static Payment bill(String id, PaymentStatus status, PaymentMethod method, long amount, boolean test, String paidAt) {
        return new Payment(id, id, id, null, null, "2026-12-01T10:00", "Jane Smith", "jane@example.com", "Asha Rao", "Visit",
                amount, "INR", status, method, null, null, null, null, null, false, test,
                Instant.parse("2026-11-01T00:00:00Z"), paidAt == null ? null : Instant.parse(paidAt));
    }
}
