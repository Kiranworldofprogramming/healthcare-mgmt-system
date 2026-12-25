package com.hcms.fs.ms.payment.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A bill for one appointment, and how it was paid.
 *
 * @param activeAppointmentId the appointment id, removed when the bill is cancelled. A unique index
 *                            on it stops an appointment being billed twice.
 * @param amount              in paise, so 50000 is 500 rupees. Never a decimal.
 * @param method              how it was paid, or the method last chosen while it is pending
 * @param gatewayOrderId      the online order. One order is reused for every attempt, because the
 *                            gateway accepts only one successful payment for an order.
 * @param refundDue           money arrived online after the bill was paid in cash or cancelled
 * @param test                paid in demo mode, so no money moved
 */
@Document("payments")
public record Payment(
        @Id String id,
        String appointmentId,
        String activeAppointmentId,
        String appointmentTime,
        String patientName,
        String patientEmail,
        String doctorName,
        String description,
        long amount,
        String currency,
        PaymentStatus status,
        PaymentMethod method,
        String gatewayOrderId,
        Instant checkoutStartedAt,
        String gatewayPaymentId,
        String receiptNumber,
        String receivedBy,
        boolean refundDue,
        boolean test,
        Instant createdAt,
        Instant paidAt) {
}
