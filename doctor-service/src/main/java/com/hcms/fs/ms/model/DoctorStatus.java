package com.hcms.fs.ms.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum DoctorStatus {
    AVAILABLE,
    NOT_AVAILABLE,
    DISABLED;

    @JsonCreator
    public static DoctorStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Value cannot be null or blank");
        }

        for (DoctorStatus status : DoctorStatus.values()) {
            if (status.name().equalsIgnoreCase(value)) {
                return status;
            }
        }

        throw new IllegalArgumentException("Value not found: " + value);
    }

    @JsonValue
    public String toValue() {return this.name();}
}
