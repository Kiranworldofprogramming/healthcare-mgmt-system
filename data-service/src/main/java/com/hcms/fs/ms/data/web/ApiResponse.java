package com.hcms.fs.ms.data.web;

/** The same shape that the other services answer with. */
public record ApiResponse<T>(String message, T data) {
}
