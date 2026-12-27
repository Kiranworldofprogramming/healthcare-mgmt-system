package com.hcms.fs.ms.controller;

import com.hcms.fs.ms.client.PatientCleanup;
import com.hcms.fs.ms.model.Patient;
import com.hcms.fs.ms.repository.PatientRepository;
import com.hcms.fs.ms.service.PatientService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PatientController.class)
@Import({PatientService.class, PatientCleanup.class})
class DeletePatientTests {

    private static final UUID ID = UUID.randomUUID();
    private static final String EMAIL = "jane+1@example.com";
    private static final Patient PATIENT = new Patient(ID, "Jane", "Smith", EMAIL, "0987654321", 30);
    private static final List<String> EXPECTED_CALLS = List.of(
            "DELETE /api/auth/patient-login/" + EMAIL + " Bearer admin",
            "POST /api/v1/appointments/patient/" + ID + "/cancel-upcoming Bearer admin");

    private static final List<String> CALLS = new CopyOnWriteArrayList<>();
    /** Calls to paths with this text fail. */
    private static volatile String failing;
    private static final HttpServer OTHERS = startOthers();

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PatientRepository repository;

    /** Stands in for auth-service and appointment-service. */
    private static HttpServer startOthers() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                CALLS.add(exchange.getRequestMethod() + " " + path + " "
                        + exchange.getRequestHeaders().getFirst("Authorization"));
                exchange.sendResponseHeaders(failing != null && path.contains(failing) ? 500 : 200, -1);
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
        String url = "http://localhost:" + OTHERS.getAddress().getPort();
        registry.add("services.auth", () -> url);
        registry.add("services.appointment", () -> url);
    }

    @AfterAll
    static void stop() {
        OTHERS.stop(0);
    }

    @BeforeEach
    void reset() {
        CALLS.clear();
        failing = null;
    }

    private ResultActions remove(String path) throws Exception {
        return mvc.perform(delete("/api/v1/patient/" + path).header("Authorization", "Bearer admin"));
    }

    @Test
    void deletesById() throws Exception {
        when(repository.findById(ID)).thenReturn(Optional.of(PATIENT));
        remove(ID.toString()).andExpect(status().isOk());
        assertEquals(EXPECTED_CALLS, CALLS);
        verify(repository).deleteById(ID);
    }

    @Test
    void deletesByEmail() throws Exception {
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(PATIENT));
        remove("email/" + EMAIL).andExpect(status().isOk());
        assertEquals(EXPECTED_CALLS, CALLS);
        verify(repository).deleteById(ID);
    }

    @Test
    void keepsTheRecordIfAnotherServiceFails() throws Exception {
        when(repository.findById(ID)).thenReturn(Optional.of(PATIENT));
        failing = "patient-login";
        remove(ID.toString()).andExpect(status().isServiceUnavailable());
        failing = "cancel-upcoming";
        remove(ID.toString()).andExpect(status().isServiceUnavailable());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void refusesUnknownPatientsAndBadIds() throws Exception {
        remove(ID.toString()).andExpect(status().isNotFound());
        remove("email/" + EMAIL).andExpect(status().isNotFound());
        remove("nonsense").andExpect(status().isBadRequest());
        assertEquals(List.of(), CALLS);
        verify(repository, never()).deleteById(any());
    }
}
