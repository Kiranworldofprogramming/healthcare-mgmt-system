package com.hcms.fs.ms.pharmacy.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.hcms.fs.ms.pharmacy.AppException;

/** Reads patients from patient-service. */
public class PatientClient {

    public record Patient(String name, String email) {
    }

    private final ServiceHttp http;
    private final String url;

    public PatientClient(ServiceHttp http, String url) {
        this.http = http;
        this.url = url;
    }

    public Patient find(String id, String token) {
        String path = url + "/all";
        var response = http.send("GET", path, token, null);
        if (!response.ok()) {
            throw ServiceHttp.unavailable(path, response.status());
        }
        for (JsonNode patient : response.body().path("data")) {
            if (id.equals(patient.path("id").asText())) {
                return new Patient(AppointmentClient.name(patient), patient.path("email").asText());
            }
        }
        throw AppException.notFound("Patient");
    }
}
