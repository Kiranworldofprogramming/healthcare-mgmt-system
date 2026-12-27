package com.hcms.fs.ms;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Date;
import java.util.concurrent.Executors;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class GatewayTests {

    private static final HttpServer BACKEND = startBackend();

    @Autowired
    private WebTestClient client;

    @Value("${local.server.port}")
    private int port;

    @Value("${jwt.secret}")
    private String secret;

    /** Stands in for every service. Paths with "slow" take longer than the library's 1 second default. */
    private static HttpServer startBackend() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            server.createContext("/", exchange -> {
                if (exchange.getRequestURI().getPath().contains("slow")) {
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                exchange.sendResponseHeaders(200, 2);
                exchange.getResponseBody().write("ok".getBytes());
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + BACKEND.getAddress().getPort();
        for (String name : new String[] {"auth", "doctor", "patient", "appointment", "payment", "pharmacy", "ai", "data"}) {
            registry.add("services." + name, () -> url);
        }
        registry.add("services.rag", () -> "http://localhost:1");
    }

    @AfterAll
    static void stop() {
        BACKEND.stop(0);
    }

    private String token(String role, long lifetime) {
        return "Bearer " + Jwts.builder().setSubject("someone").claim("role", role).claim("email", "me@example.com")
                .setExpiration(new Date(System.currentTimeMillis() + lifetime))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))).compact();
    }

    private WebTestClient.ResponseSpec call(String method, String path, String authorization) {
        // A URI, because the client would change a string such as /a//b.
        var request = client.method(HttpMethod.valueOf(method)).uri(URI.create("http://localhost:" + port + path));
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return request.exchange();
    }

    @Test
    void signInNeedsNoToken() {
        call("POST", "/api/auth/signin", null).expectStatus().isOk();
    }

    @ParameterizedTest
    @CsvSource({"doctor/all", "patient/all", "appointments/all", "payments", "pharmacy/sales", "ai/chat", "rag/ask", "data/files"})
    void otherServicesNeedOne(String path) {
        call("GET", "/api/v1/" + path, null).expectStatus().isUnauthorized();
    }

    /** The guide is down in these tests, so 503 means that the request got past the login check. */
    @Test
    void visitorsCanAskTheGuide() {
        call("POST", "/api/v1/rag/visitors/ask", null).expectStatus().isEqualTo(503);
    }

    @ParameterizedTest
    @CsvSource({
        "GET,  rag/visitors/ask",
        "POST, rag/visitors/ask/more",
        "POST, rag/visitors/../documents",
        "POST, rag/visitors/ask/../../documents",
        "POST, rag/visitors/ask%2F..%2F..%2Fdocuments",
        "POST, rag/ask",
        "POST, rag/documents",
        "POST, rag/evals",
    })
    void visitorsCanDoNothingElseWithTheGuide(String method, String path) {
        call(method, "/api/v1/" + path, null).expectStatus().isUnauthorized();
    }

    @Test
    void refusesDamagedAndExpiredTokens() {
        call("GET", "/api/v1/doctor/all", "Bearer nonsense").expectStatus().isUnauthorized();
        call("GET", "/api/v1/doctor/all", token("ROLE_ADMIN", -1000)).expectStatus().isUnauthorized();
    }

    @ParameterizedTest
    @CsvSource({
        "ADMIN,   GET,    patient/all,                       200",
        "PATIENT, GET,    patient/all,                       403",
        "DOCTOR,  GET,    patient/all,                       403",
        "PATIENT, HEAD,   patient/all,                       403",
        "PATIENT, GET,    patient//all,                      403",
        "PATIENT, GET,    patient/%61ll,                     403",
        "PATIENT, GET,    patient/all;x=1,                   403",
        "PATIENT, GET,    patient/x/../all,                  403",
        "PATIENT, GET,    patient/email/me@example.com,      200",
        "PATIENT, GET,    patient/email/me%40example.com,    200",
        "PATIENT, GET,    patient/email/other@example.com,   403",
        "ADMIN,   GET,    patient/email/other@example.com,   200",
        "PATIENT, POST,   patient/,                          200",
        "DOCTOR,  POST,   patient/,                          403",
        "ADMIN,   DELETE, patient/1,                         200",
        "ADMIN,   DELETE, patient/email/other@example.com,   200",
        "PATIENT, DELETE, patient/1,                         403",
        "DOCTOR,  DELETE, patient/1,                         403",
        "PATIENT, DELETE, patient/email/me@example.com,      403",
        "DOCTOR,  DELETE, patient/email/other@example.com,   403",
        "PATIENT, GET,    doctor/all,                        200",
        "PATIENT, POST,   doctor,                            403",
        "ADMIN,   POST,   doctor,                            200",
        "DOCTOR,  PUT,    doctor/1,                          200",
        "DOCTOR,  DELETE, doctor/1,                          403",
        "PATIENT, GET,    appointments/all,                  403",
        "PATIENT, GET,    appointments/doctor/1,             403",
        "PATIENT, GET,    appointments/patient/1,            200",
        "PATIENT, PUT,    appointments,                      200",
        "PATIENT, POST,   appointments/create,               200",
        "ADMIN,   POST,   appointments/patient/1/cancel-upcoming, 200",
        "PATIENT, POST,   appointments/patient/1/cancel-upcoming, 403",
        "DOCTOR,  POST,   appointments/patient/1/cancel-upcoming, 403",
    })
    void checksRoles(String role, String method, String path, int status) {
        call(method, "/api/v1/" + path, token("ROLE_" + role, 60_000)).expectStatus().isEqualTo(status);
    }

    @Test
    void waitsForServicesThatNeedMoreThanASecond() {
        call("GET", "/api/v1/doctor/slow", token("ROLE_ADMIN", 60_000)).expectStatus().isOk();
    }

    @Test
    void saysWhenAServiceIsDown() {
        call("POST", "/api/v1/rag/ask", token("ROLE_ADMIN", 60_000))
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.message")
                .isEqualTo("The hospital guide is temporarily unavailable. Please try again later.");
    }
}
