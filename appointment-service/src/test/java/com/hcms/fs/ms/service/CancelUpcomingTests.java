package com.hcms.fs.ms.service;

import com.hcms.fs.ms.model.Appointment;
import com.hcms.fs.ms.model.AppointmentStatus;
import com.hcms.fs.ms.model.Doctor;
import com.hcms.fs.ms.model.Patient;
import com.hcms.fs.ms.repository.AppointmentRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = AppointmentService.class, webEnvironment = WebEnvironment.NONE)
class CancelUpcomingTests {

    @Autowired
    private AppointmentService service;
    @MockitoBean
    private AppointmentRepo repo;
    @MockitoBean
    private RestTemplate restTemplate;
    @MockitoBean
    private KafkaTemplate<String, String> kafka;

    private static Appointment appointment(int hoursFromNow, AppointmentStatus status) {
        LocalDateTime time = LocalDateTime.now(ZoneId.of("Asia/Kolkata")).plusHours(hoursFromNow);
        return new Appointment(UUID.randomUUID(), new Patient(), new Doctor(), time, status, "", "");
    }

    @Test
    void cancelsOnlyOpenAppointmentsThatHaveNotStarted() throws Exception {
        Appointment pending = appointment(1, AppointmentStatus.PENDING);
        Appointment confirmed = appointment(48, AppointmentStatus.CONFIRMED);
        Appointment past = appointment(-1, AppointmentStatus.CONFIRMED);
        Appointment completed = appointment(1, AppointmentStatus.COMPLETED);
        when(repo.findByPatientId(eq("p1"), any())).thenReturn(List.of(pending, confirmed, past, completed));
        when(kafka.send(any(String.class), any(String.class))).thenReturn(new CompletableFuture<>());

        assertEquals(2, service.cancelUpcoming("p1"));

        assertEquals(AppointmentStatus.REJECTED, pending.getStatus());
        assertEquals(AppointmentStatus.REJECTED, confirmed.getStatus());
        assertEquals(AppointmentStatus.CONFIRMED, past.getStatus());
        assertEquals(AppointmentStatus.COMPLETED, completed.getStatus());
        verify(repo).saveAll(List.of(pending, confirmed));
        verify(kafka, timeout(2000).times(2)).send(any(String.class), contains("REJECTED"));
    }
}
