package com.hcms.fs.ms.payment;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;

/** Reads appointments from appointment-service. */
public class AppointmentClient {

    public record Appointment(
            String id, String time, String status, String patientName, String patientEmail, String doctorName) {
    }

    private final JsonHttp http;
    private final String url;

    public AppointmentClient(JsonHttp http, String url) {
        this.http = http;
        this.url = url;
    }

    // appointment-service cannot fetch a single appointment, so this looks through the patient's.
    public Optional<Appointment> find(String patientId, String appointmentId, String token) {
        for (JsonNode a : http.send("GET", url + "/patient/" + patientId, "Bearer " + token, null)) {
            if (appointmentId.equals(a.path("id").asText())) {
                return Optional.of(new Appointment(
                        appointmentId,
                        a.path("appointmentTime").asText(),
                        a.path("status").asText(),
                        name(a.path("patient")),
                        a.path("patient").path("email").asText(),
                        name(a.path("doctor"))));
            }
        }
        return Optional.empty();
    }

    private static String name(JsonNode person) {
        return person.path("firstName").asText().trim() + " " + person.path("lastName").asText().trim();
    }
}
