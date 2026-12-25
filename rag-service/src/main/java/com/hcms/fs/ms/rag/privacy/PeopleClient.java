package com.hcms.fs.ms.rag.privacy;

import com.hcms.fs.ms.rag.AppException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the patients and doctors that the hospital knows, with the admin's own login. Keeps no copy. */
public class PeopleClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper mapper = new JsonMapper();
    private final List<String> urls;

    public PeopleClient(String doctorUrl, String patientUrl) {
        this.urls = List.of(doctorUrl + "/all", patientUrl + "/all");
    }

    /** Fails if either service cannot be reached, because their people could then slip through. */
    public List<Person> findAll(String token) {
        List<Person> people = new ArrayList<>();
        for (String url : urls) {
            for (JsonNode person : read(url, token).path("data")) {
                String name = person.path("firstName").asString("").trim() + " "
                        + person.path("lastName").asString("").trim();
                people.add(new Person(name, person.path("address").asString("")));
            }
        }
        return people;
    }

    private JsonNode read(String url, String token) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token)
                    .build();
            HttpResponse<String> response = http.send(request, BodyHandlers.ofString());
            if (response.statusCode() / 100 == 2) {
                return mapper.readTree(response.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | JacksonException e) {
            // Reported below
        }
        throw new AppException(503, "The patient and doctor records cannot be reached, so names cannot be "
                + "checked. Try again soon.");
    }
}
