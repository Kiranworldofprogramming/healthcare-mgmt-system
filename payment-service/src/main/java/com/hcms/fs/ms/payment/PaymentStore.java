package com.hcms.fs.ms.payment;

import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Saves bills. Every change names the state it expects, and returns empty if the bill is no longer in
 * it, so two people acting at once cannot both succeed.
 */
public interface PaymentStore {

    /** How a bill was settled. */
    record Settlement(
            PaymentMethod method, String gatewayPaymentId, String receivedBy, boolean test, Instant paidAt) {
    }

    /** Returns false if the appointment or sale already has a bill. */
    boolean insert(Payment bill);

    Optional<Payment> findById(String id);

    /** The bill of a sale of medicines, unless it was cancelled. */
    Optional<Payment> findActiveBySaleId(String saleId);

    /** Newest first. */
    List<Payment> findAll();

    /** Newest first. */
    List<Payment> findByPatientEmail(String email);

    /** Paid bills whose payment arrived from the first time up to, but not including, the second. */
    List<Payment> findPaidBetween(Instant from, Instant to);

    /** Bills of any status whose online checkout was opened after the given time. */
    List<Payment> findCheckedOutSince(Instant since);

    /** Notes that a checkout is being opened on a pending bill. */
    Optional<Payment> startCheckout(String id, PaymentMethod method, Instant at);

    /** Swaps the online order of a pending bill, if it still has the expected one (or null). */
    Optional<Payment> replaceOrder(String id, String expectedOrderId, String newOrderId);

    /** Marks a pending bill as paid. */
    Optional<Payment> settle(String id, Settlement settlement, String receiptNumber);

    /** Cancels a pending bill. */
    Optional<Payment> cancel(String id);

    void flagRefund(String id, String gatewayPaymentId);
}
