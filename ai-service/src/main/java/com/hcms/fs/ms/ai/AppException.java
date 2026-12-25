package com.hcms.fs.ms.ai;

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
}
