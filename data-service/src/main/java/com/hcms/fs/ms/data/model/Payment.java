package com.hcms.fs.ms.data.model;

import java.time.Instant;
import java.util.Locale;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in payment-service, which explains them. */
@Document("payments")
public record Payment(
        @Id String id, String appointmentId, String activeAppointmentId, String saleId, String activeSaleId,
        String appointmentTime, String patientName, String patientEmail, String doctorName,
        String description, long amount, String currency, PaymentStatus status, PaymentMethod method,
        String gatewayOrderId, Instant checkoutStartedAt, String gatewayPaymentId, String receiptNumber,
        String receivedBy, boolean refundDue, boolean test, Instant createdAt, Instant paidAt) {

    /** What a bill is for. Only an appointment has a time, and only one of the two ids is set. */
    public record Subject(
            String appointmentId, String saleId, String appointmentTime, String patientName,
            String patientEmail, String doctorName) {
    }

    /** @param method null unless it is paid */
    public static Payment of(
            String id, Subject subject, String description, long amount, PaymentStatus status,
            PaymentMethod method, String admin, Instant createdAt) {
        boolean active = status != PaymentStatus.CANCELLED;
        boolean paid = status == PaymentStatus.PAID;
        boolean cash = method == PaymentMethod.CASH;
        return new Payment(id, subject.appointmentId(), active ? subject.appointmentId() : null,
                subject.saleId(), active ? subject.saleId() : null, subject.appointmentTime(),
                subject.patientName(), subject.patientEmail(), subject.doctorName(), description, amount, "INR",
                status, method, null, null, null,
                paid ? "R-" + id.substring(0, 8).toUpperCase(Locale.ROOT) : null, cash ? admin : null, false,
                // As in demo mode, where only card and UPI payments are marked as tests.
                paid && !cash, createdAt, paid ? createdAt : null);
    }
}
