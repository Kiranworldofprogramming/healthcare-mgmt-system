package com.hcms.fs.ms.data.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in patient-service. */
@Document("patients")
public record Patient(
        @Id String id, String firstName, String lastName, String email, String phone, Integer age) {

    public String name() {
        return firstName.trim() + " " + lastName.trim();
    }
}
