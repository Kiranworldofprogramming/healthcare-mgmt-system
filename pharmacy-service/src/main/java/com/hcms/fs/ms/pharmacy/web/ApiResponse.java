package com.hcms.fs.ms.pharmacy.web;

/** The same shape that the doctor and patient services answer with. */
public record ApiResponse<T>(String message, T data) {

    public static <T> ApiResponse<T> of(String message, T data) {
        return new ApiResponse<>(message, data);
    }
}
