package com.hcms.fs.ms.data.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in doctor-service. */
@Document("doctors")
public record Doctor(
        @Id String id, String firstName, String lastName, String email, String phone, String speciality,
        Integer yearsOfExperience, DoctorStatus status) {

    public String name() {
        return firstName.trim() + " " + lastName.trim();
    }
}
