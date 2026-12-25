package com.hcms.fs.ms.payment.gateway;

import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import java.util.Optional;

/** Takes card and UPI payments. Card numbers and UPI PINs never reach this service. */
public interface OnlineGateway {

    record Completed(String paymentId, PaymentMethod method) {
    }

    /** Tells the website which checkout to open. */
    String mode();

    /** The public key the website needs, or null. */
    String publicKey();

    /** Creates an order for the bill's amount and returns its id. */
    String createOrder(Payment bill);

    /** Whether this gateway created the order. It did not if the mode has changed since. */
    boolean owns(String orderId);

    /** Asks the gateway whether the bill's order has been paid in full. */
    Optional<Completed> findCompleted(Payment bill);
}
