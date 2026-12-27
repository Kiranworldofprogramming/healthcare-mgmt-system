package com.hcms.fs.ms.ai.hospital;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hcms.fs.ms.ai.AppException;
import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.Caller.Role;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/** Reads from the other services. Nothing here changes any data. */
public class HospitalClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String doctorUrl;
    private final String patientUrl;
    private final String appointmentUrl;
    private final String paymentUrl;

    public HospitalClient(String doctorUrl, String patientUrl, String appointmentUrl, String paymentUrl) {
        this.doctorUrl = doctorUrl;
        this.patientUrl = patientUrl;
        this.appointmentUrl = appointmentUrl;
        this.paymentUrl = paymentUrl;
    }

    public List<Doctor> doctors(Caller caller) {
        return list(data(doctorUrl + "/all", caller), Doctor.class);
    }

    /** Only offered to admins. See AdminTools. */
    public List<Patient> patients(Caller caller) {
        return list(data(patientUrl + "/all", caller), Patient.class);
    }

    /** The patient record that belongs to the login. */
    public Optional<Patient> ownPatient(Caller caller) {
        JsonNode found = data(patientUrl + "/email/" + encode(caller.email()), caller);
        return found.isMissingNode()
                ? Optional.empty()
                : Optional.of(mapper.convertValue(found, Patient.class));
    }

    /** Everyone's for an admin, otherwise only their own. */
    public List<Appointment> appointments(Caller caller) {
        if (caller.role() == Role.ROLE_ADMIN) {
            return list(get(appointmentUrl + "/all", caller), Appointment.class);
        }
        boolean isDoctor = caller.role() == Role.ROLE_DOCTOR;
        String records = isDoctor ? doctorUrl : patientUrl;
        String id = data(records + "/email/" + encode(caller.email()), caller).path("id").asText();
        return id.isEmpty()
                ? List.of()
                : list(get(appointmentUrl + (isDoctor ? "/doctor/" : "/patient/") + id, caller), Appointment.class);
    }

    /** Only offered to admins. See AdminTools. */
    public MonthlyPayments payments(YearMonth month, Caller caller) {
        JsonNode found = data(paymentUrl + "/summary?month=" + month, caller);
        if (!found.isObject()) {
            throw unreachable();
        }
        return mapper.convertValue(found, MonthlyPayments.class);
    }

    private JsonNode data(String url, Caller caller) {
        return get(url, caller).path("data");
    }

    /** Returns an empty answer if the record does not exist. */
    private JsonNode get(String url, Caller caller) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + caller.token())
                    .build();
            HttpResponse<String> response = http.send(request, BodyHandlers.ofString());
            JsonNode body = mapper.readTree(response.body());
            if (response.statusCode() / 100 == 2) {
                return body;
            }
            // The services report a missing record as a server error, so read the message.
            if (body.path("message").asText().toLowerCase().contains("not found")) {
                return mapper.missingNode();
            }
            throw unreachable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unreachable();
        } catch (IOException e) {
            throw unreachable();
        }
    }

    private <T> List<T> list(JsonNode items, Class<T> type) {
        JavaType listOfType = mapper.getTypeFactory().constructCollectionType(List.class, type);
        return items.isArray() ? mapper.convertValue(items, listOfType) : List.of();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static AppException unreachable() {
        return new AppException(503, "The hospital records cannot be reached. Try again soon.");
    }
}
