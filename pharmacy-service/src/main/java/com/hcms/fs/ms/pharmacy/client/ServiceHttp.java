package com.hcms.fs.ms.pharmacy.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hcms.fs.ms.pharmacy.AppException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Calls the other services with the login token of the person who is asking. */
public class ServiceHttp {

    private static final Logger logger = LoggerFactory.getLogger(ServiceHttp.class);

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    record Response(int status, JsonNode body) {

        boolean ok() {
            return status / 100 == 2;
        }

        String message() {
            return body.path("message").asText();
        }
    }

    /** @param body sent as JSON, or null for none */
    Response send(String method, String url, String token, Object body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .method(method, body == null
                            ? BodyPublishers.noBody()
                            : BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = client.send(request, BodyHandlers.ofString());
            return new Response(response.statusCode(), mapper.readTree(response.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable(url, e);
        } catch (IOException e) {
            throw unavailable(url, e);
        }
    }

    static AppException unavailable(String url, Object reason) {
        logger.error("{} failed: {}", url, String.valueOf(reason));
        return new AppException(503, "Another hospital service cannot be reached. Try again in a few minutes.");
    }
}
