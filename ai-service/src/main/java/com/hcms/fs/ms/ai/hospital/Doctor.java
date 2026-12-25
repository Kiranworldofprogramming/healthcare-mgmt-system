package com.hcms.fs.ms.ai.hospital;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Doctor(
        String id,
        String firstName,
        String lastName,
        String email,
        String phone,
        String speciality,
        int yearsOfExperience,
        String status) implements Person {

    public boolean isAvailable() {
        return "AVAILABLE".equals(status);
    }
}
