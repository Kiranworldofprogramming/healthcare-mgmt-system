package com.hcms.fs.ms.ai.assistant;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Something the assistant prepared. Nothing is saved: the website shows it on a card, and only saves it,
 * through the other services, when the person confirms. So neither a mistake by the AI nor instructions
 * hidden in an uploaded file can change a record.
 */
public sealed interface Proposal {

    /** Tells the website which card to show. */
    @JsonProperty
    String getKind();

    record NewDoctor(Details doctor) implements Proposal {

        public record Details(
                String firstName,
                String lastName,
                String email,
                String phone,
                String speciality,
                int yearsOfExperience,
                String status) {
        }

        @Override
        public String getKind() {
            return "doctor";
        }
    }

    record NewAppointment(
            String patientId,
            String patientName,
            String doctorId,
            String doctorName,
            String speciality,
            String appointmentTime,
            String notes) implements Proposal {

        @Override
        public String getKind() {
            return "appointment";
        }
    }
}
