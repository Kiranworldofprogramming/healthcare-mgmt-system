package com.hcms.fs.ms.payment;

/** A problem to show to the person, with the HTTP status that fits it. */
public class PaymentException extends RuntimeException {

    private final int status;

    public PaymentException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }

    public static PaymentException notFound() {
        return new PaymentException(404, "Bill not found");
    }

    public static PaymentException conflict(String message) {
        return new PaymentException(409, message);
    }
}
