package com.hcms.fs.ms.pharmacy.client;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;

/** Reads appointments from appointment-service. */
public class AppointmentClient {

    public record Appointment(
            String status, String patientName, String patientEmail, String doctorName, String doctorEmail) {
    }

    private final ServiceHttp http;
    private final String url;

    public AppointmentClient(ServiceHttp http, String url) {
        this.http = http;
        this.url = url;
    }

    // appointment-service cannot fetch a single appointment, so this looks through the doctor's.
    public Optional<Appointment> find(String doctorId, String appointmentId, String token) {
        String path = url + "/doctor/" + doctorId;
        var response = http.send("GET", path, token, null);
        if (!response.ok()) {
            throw ServiceHttp.unavailable(path, response.status());
        }
        for (JsonNode a : response.body()) {
            if (appointmentId.equals(a.path("id").asText())) {
                JsonNode patient = a.path("patient");
                JsonNode doctor = a.path("doctor");
                return Optional.of(new Appointment(a.path("status").asText(), name(patient),
                        patient.path("email").asText(), name(doctor), doctor.path("email").asText()));
            }
        }
        return Optional.empty();
    }

    static String name(JsonNode person) {
        return person.path("firstName").asText().trim() + " " + person.path("lastName").asText().trim();
    }
}
