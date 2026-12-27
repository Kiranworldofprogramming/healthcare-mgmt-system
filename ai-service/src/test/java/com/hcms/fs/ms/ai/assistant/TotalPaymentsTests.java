package com.hcms.fs.ms.ai.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hcms.fs.ms.ai.AppException;
import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.Caller.Role;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.agent.tool.ToolSpecifications;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotalPaymentsTests {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Caller ADMIN = new Caller("admin", "admin@example.com", Role.ROLE_ADMIN, "token");

    private final List<String> calls = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String body;
    /** Stands in for payment-service. */
    private HttpServer payments;
    private AdminTools tools;

    @BeforeEach
    void start() throws IOException {
        payments = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        payments.createContext("/", exchange -> {
            calls.add(exchange.getRequestURI() + " " + exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        payments.start();
        String url = "http://localhost:" + payments.getAddress().getPort() + "/payments";
        tools = new AdminTools(new HospitalClient("", "", "", url), ADMIN, ZONE);
    }

    @AfterEach
    void stop() {
        payments.stop(0);
    }

    private static String summary(long total, int count, long test, String byMethod) {
        return """
                {"message": "ok", "data": {"month": "2026-01", "currency": "INR", "total": %d, "payments": %d,
                "testAmount": %d, "byMethod": %s}}""".formatted(total, count, test, byMethod);
    }

    @Test
    void givesTheTotalInRupees() {
        body = summary(15_000_050, 3, 0, "{\"UPI\": 5, \"CASH\": 15000045}");
        assertEquals("Total paid in 2026-01: INR 150000.50. Number of payments: 3. CASH: INR 150000.45. UPI: INR 0.05.",
                tools.totalPayments("2026-01"));
        assertEquals(List.of("/payments/summary?month=2026-01 Bearer token"), calls);
    }

    @Test
    void saysWhenTheMonthIsRunningOrPaymentsWereTests() {
        body = summary(10_000, 1, 10_000, "{\"UPI\": 10000}");
        String answer = tools.totalPayments(YearMonth.now(ZONE).toString());
        assertTrue(answer.contains(" so far: INR 100.00"), answer);
        assertTrue(answer.contains("INR 100.00 of the total was paid in demo mode"), answer);
    }

    @Test
    void refusesBadAndFutureMonthsWithoutAsking() {
        assertEquals("The month must look like 2026-12.", tools.totalPayments("December"));
        assertEquals("The month must look like 2026-12.", tools.totalPayments(null));
        assertEquals("That month has not started yet.",
                tools.totalPayments(YearMonth.now(ZONE).plusMonths(1).toString()));
        assertTrue(calls.isEmpty());
    }

    @Test
    void neverReportsAFailureAsZero() {
        body = "{\"message\": \"Bill not found\"}";
        status = 404;
        assertThrows(AppException.class, () -> tools.totalPayments("2026-01"));
        status = 503;
        assertThrows(AppException.class, () -> tools.totalPayments("2026-01"));
    }

    @Test
    void onlyAdminsHaveTheTool() {
        assertTrue(names(AdminTools.class).contains("totalPayments"));
        assertFalse(names(PatientTools.class).contains("totalPayments"));
        assertFalse(names(HospitalTools.class).contains("totalPayments"));
    }

    private static List<String> names(Class<?> tools) {
        return ToolSpecifications.toolSpecificationsFrom(tools).stream().map(ToolSpecification::name).toList();
    }
}
