package com.hcms.fs.ms.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/** Removes what other services keep for a patient, using the admin's own login token. */
@Component
public class PatientCleanup {

    private final RestClient client;
    private final String authUrl;
    private final String appointmentUrl;

    public PatientCleanup(
            @Value("${services.auth}") String authUrl, @Value("${services.appointment}") String appointmentUrl) {
        // Both calls together must finish within the gateway's 10 seconds.
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(1000);
        requests.setReadTimeout(3000);
        this.client = RestClient.builder().requestFactory(requests).build();
        this.authUrl = authUrl;
        this.appointmentUrl = appointmentUrl;
    }

    public void deleteLogin(String email, String authorization) {
        client.delete().uri(authUrl + "/api/auth/patient-login/{email}", email)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve().toBodilessEntity();
    }

    public void cancelUpcomingAppointments(UUID patientId, String authorization) {
        client.post().uri(appointmentUrl + "/api/v1/appointments/patient/{id}/cancel-upcoming", patientId)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve().toBodilessEntity();
    }
}
