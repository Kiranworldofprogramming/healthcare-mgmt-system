package com.hcms.fs.ms.payment.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.hcms.fs.ms.payment.JsonHttp;
import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

/** Razorpay Standard Checkout: https://razorpay.com/docs/api/orders */
public class RazorpayGateway implements OnlineGateway {

    private final JsonHttp http;
    private final String url;
    private final String keyId;
    private final String authorization;

    public RazorpayGateway(JsonHttp http, String url, String keyId, String keySecret) {
        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new IllegalStateException(
                    "PAYMENT_MODE is razorpay, so RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET must be set");
        }
        this.http = http;
        this.url = url;
        this.keyId = keyId;
        this.authorization = "Basic " + Base64.getEncoder()
                .encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String mode() {
        return "razorpay";
    }

    @Override
    public String publicKey() {
        return keyId;
    }

    @Override
    public String createOrder(Payment bill) {
        return http.send("POST", url + "/orders", authorization, Map.of(
                "amount", bill.amount(),
                "currency", bill.currency(),
                "receipt", bill.id())).path("id").asText();
    }

    @Override
    public boolean owns(String orderId) {
        return orderId.startsWith("order_");
    }

    // Asking Razorpay directly means a result sent by the browser is never trusted, and a payment is
    // still found if the customer closes the page too early.
    @Override
    public Optional<Completed> findCompleted(Payment bill) {
        JsonNode payments = http.send(
                "GET", url + "/orders/" + bill.gatewayOrderId() + "/payments", authorization, null);
        for (JsonNode p : payments.path("items")) {
            boolean fullAmount = p.path("amount").asLong() == bill.amount()
                    && bill.currency().equals(p.path("currency").asText());
            if (!fullAmount) {
                continue;
            }
            String id = p.path("id").asText();
            String status = p.path("status").asText();
            if (status.equals("authorized")) {
                // Approved by the bank, but refunded automatically unless it is captured.
                status = http.send("POST", url + "/payments/" + id + "/capture", authorization, Map.of(
                        "amount", bill.amount(), "currency", bill.currency())).path("status").asText();
            }
            if (status.equals("captured")) {
                return Optional.of(new Completed(id, methodOf(p, bill)));
            }
        }
        return Optional.empty();
    }

    private static PaymentMethod methodOf(JsonNode payment, Payment bill) {
        return switch (payment.path("method").asText()) {
            case "upi" -> PaymentMethod.UPI;
            case "card", "emi" -> PaymentMethod.CARD;
            default -> bill.method();
        };
    }
}
