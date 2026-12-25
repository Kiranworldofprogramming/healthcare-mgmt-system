package com.hcms.fs.ms.pharmacy;

/** A problem to show to the person, with the HTTP status that fits it. */
public class AppException extends RuntimeException {

    private final int status;

    public AppException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }

    public static AppException invalid(String message) {
        return new AppException(400, message);
    }

    public static AppException notFound(String what) {
        return new AppException(404, what + " not found");
    }

    public static AppException conflict(String message) {
        return new AppException(409, message);
    }
}
