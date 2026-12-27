package com.hcms.fs.ms.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Answers for a service that is down or too slow. */
@RestController
public class FallbackController {

    private static final Map<String, String> NAMES = Map.of(
            "auth", "Sign-in",
            "doctor", "The doctor service",
            "patient", "The patient service",
            "appointment", "The appointment service",
            "payment", "The payment service",
            "pharmacy", "The pharmacy",
            "ai", "The assistant",
            "rag", "The hospital guide",
            "data", "Loading data");

    // Every method, because a forwarded request keeps its own.
    @RequestMapping("/fallback/{service}")
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public Map<String, String> fallback(@PathVariable("service") String service) {
        return Map.of("message", NAMES.getOrDefault(service, "This service")
                + " is temporarily unavailable. Please try again later.");
    }
}
