package com.hcms.fs.ms.payment.web;

import com.hcms.fs.ms.payment.JsonHttp.UpstreamException;
import com.hcms.fs.ms.payment.PaymentException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ErrorHandler {

    private static final Logger logger = LoggerFactory.getLogger(ErrorHandler.class);

    @ExceptionHandler(PaymentException.class)
    public ResponseEntity<ApiResponse<Void>> handle(PaymentException e) {
        return ResponseEntity.status(e.status()).body(ApiResponse.of(e.getMessage(), null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<List<String>>> handle(MethodArgumentNotValidException e) {
        List<String> errors = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        return ResponseEntity.badRequest().body(ApiResponse.of("Validation failed", errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handle(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(ApiResponse.of("The request could not be read", null));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiResponse<Void>> handleBadParameter(Exception e) {
        return ResponseEntity.badRequest().body(ApiResponse.of("The request has a missing or invalid value", null));
    }

    @ExceptionHandler(UpstreamException.class)
    public ResponseEntity<ApiResponse<Void>> handle(UpstreamException e) {
        logger.error("A service that payments depend on failed", e);
        return ResponseEntity.status(503)
                .body(ApiResponse.of("Payments are temporarily unavailable. Try again in a few minutes.", null));
    }
}
