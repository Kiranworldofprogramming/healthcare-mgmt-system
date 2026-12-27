package com.hcms.fs.ms.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hcms.fs.ms.exception.ResourceNotFoundException;
import com.hcms.fs.ms.model.Appointment;
import com.hcms.fs.ms.model.AppointmentStatus;
import com.hcms.fs.ms.model.Doctor;
import com.hcms.fs.ms.model.Patient;
import com.hcms.fs.ms.payload.request.AppointmentRequest;
import com.hcms.fs.ms.payload.response.GenericResponse;
import com.hcms.fs.ms.repository.AppointmentRepo;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
public class AppointmentService {

    @Value("${app.environment}")
    private String environment;

    @Autowired
    private AppointmentRepo appointmentRepo;

    @Autowired
    private RestTemplate restTemplate;

    @Value("${doctor.service.url}")
    private String doctorServiceUrl;

    @Value("${patient.service.url}")
    private String patientServiceUrl;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Value("${spring.kafka.topic.name}")
    private String topicName;

    @Value("${clinic.timezone}")
    private ZoneId timezone;

    private static final Logger logger = LoggerFactory.getLogger(AppointmentService.class);

    public String bookAppointment(AppointmentRequest appointment) {
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            objectMapper.registerModule(new JavaTimeModule());

            Doctor doctor = fetchDoctorDetails(appointment.getDoctorId().toString());
            logger.info("Fetched doctor details inside book appointment: {}", objectMapper.writeValueAsString(doctor));

            Patient patient = fetchPatientDetails(appointment.getPatientId().toString());
            logger.info("Fetched patient details inside book appointment: {}", objectMapper.writeValueAsString(patient));

            UUID generatedId = UUID.randomUUID();
            Appointment newAppointment = new Appointment();
            newAppointment.setId(generatedId);
            newAppointment.setDoctor(doctor);
            newAppointment.setPatient(patient);
            newAppointment.setAppointmentTime(appointment.getAppointmentTime());
            newAppointment.setDoctorComments(appointment.getDoctorComments());
            newAppointment.setNotes(appointment.getNotes());
            newAppointment.setStatus(AppointmentStatus.PENDING);

            String appointmentId = String.valueOf(appointmentRepo.save(newAppointment).getId());
            String appointmentJson = objectMapper.writeValueAsString(newAppointment);
            sendEventToKafka(appointmentJson);
            return appointmentId;
        } catch (Exception e) {
            throw new ResourceNotFoundException("Error booking appointment: " + e.getMessage());
        }
    }

    public List<Appointment> getByDoctorId(String doctorId) {
        return appointmentRepo.findByDoctorId(doctorId, Sort.by(Sort.Direction.ASC, "appointmentTime"));
    }

    public List<Appointment> getByPatientId(String patientId) {
        return appointmentRepo.findByPatientId(patientId, Sort.by(Sort.Direction.ASC, "appointmentTime"));
    }

    public List<Appointment> getAllAppointments() {
        return appointmentRepo.findAllByOrderByAppointmentTimeAsc();
    }

    public String updateAppointment(AppointmentRequest appointment) {
        try {
            Appointment existingAppointment = appointmentRepo.findById(UUID.fromString(appointment.getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with ID: " + appointment.getId()));

            Map<String, Object> doctor = restTemplate.getForObject(doctorServiceUrl + "/" + appointment.getDoctorId(), Map.class);
            if (doctor == null || doctor.isEmpty()) {
                throw new ResourceNotFoundException("Doctor not found with ID: " + appointment.getDoctorId());
            }

            Map<String, Object>  patient = restTemplate.getForObject(patientServiceUrl + "/" + appointment.getPatientId(), Map.class);
            if (patient == null || patient.isEmpty()) {
                throw new ResourceNotFoundException("Patient not found with ID: " + appointment.getPatientId());
            }

            Map<String, Object> doctorData = (Map<String, Object>) doctor.get("data");

            Doctor doctor1 = new Doctor();
            doctor1.setId((String) doctorData.get("id"));
            doctor1.setFirstName((String) doctorData.get("firstName"));
            doctor1.setLastName((String) doctorData.get("lastName"));
            doctor1.setEmail((String) doctorData.get("email"));
            doctor1.setPhone((String) doctorData.get("phone"));
            doctor1.setSpeciality((String) doctorData.get("speciality"));
            doctor1.setYearsOfExperience((Integer) doctorData.get("yearsOfExperience"));
            doctor1.setStatus((String) doctorData.get("status"));


            Map<String, Object> patientData = (Map<String, Object>) patient.get("data");

            Patient patient1 = new Patient();
            patient1.setId((String) patientData.get("id"));
            patient1.setFirstName((String) patientData.get("firstName"));
            patient1.setLastName((String) patientData.get("lastName"));
            patient1.setEmail((String) patientData.get("email"));
            patient1.setPhone((String) patientData.get("phone"));
            patient1.setAge((Integer) patientData.get("age"));

            existingAppointment.setDoctor(doctor1);
            existingAppointment.setPatient(patient1);
            existingAppointment.setAppointmentTime(appointment.getAppointmentTime());
            existingAppointment.setNotes(appointment.getNotes());
            existingAppointment.setDoctorComments(appointment.getDoctorComments());
            existingAppointment.setStatus(AppointmentStatus.fromValue(appointment.getStatus()));

            String idResponse = String.valueOf(appointmentRepo.save(existingAppointment).getId());

            ObjectMapper objectMapper = new ObjectMapper();
            objectMapper.registerModule(new JavaTimeModule());
            String appointmentJson = objectMapper.writeValueAsString(existingAppointment);
            sendEventToKafka(appointmentJson);

            return idResponse;


        } catch (Exception e) {
            throw new ResourceNotFoundException("Error updating appointment: " + e.getMessage());
        }
    }

    /** Cancels the patient's pending and confirmed appointments that have not started. */
    public int cancelUpcoming(String patientId) throws JsonProcessingException {
        LocalDateTime now = LocalDateTime.now(timezone);
        List<Appointment> upcoming = getByPatientId(patientId).stream()
                .filter(a -> a.getAppointmentTime().isAfter(now))
                .filter(a -> a.getStatus() == AppointmentStatus.PENDING
                        || a.getStatus() == AppointmentStatus.CONFIRMED)
                .toList();
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        List<String> events = new ArrayList<>();
        for (Appointment appointment : upcoming) {
            appointment.setStatus(AppointmentStatus.REJECTED);
            events.add(objectMapper.writeValueAsString(appointment));
        }
        appointmentRepo.saveAll(upcoming);
        // Each send can wait a minute if Kafka is down, and the caller should not wait for the emails.
        CompletableFuture.runAsync(() -> events.forEach(this::sendEventToKafka));
        return upcoming.size();
    }

    private void sendEventToKafka(String appointmentJson) {
        CompletableFuture<SendResult<String, String>> completableFuture;
        try {
            completableFuture = kafkaTemplate.send(topicName, appointmentJson);
        } catch (KafkaException e) {
            // The appointment is already saved, so only its email is lost.
            logger.error("Failed to send message to topic: {}", topicName, e);
            return;
        }

        completableFuture.whenComplete((r, e) -> {
            if (e == null) {
                RecordMetadata metadata = r.getRecordMetadata();
                logger.info("Message sent successfully to topic: {}", topicName);
                logger.info("Partition: {}, Offset: {}", metadata.partition(), metadata.offset());
            } else {
                logger.error("Failed to send message to topic: {}", topicName);
                logger.error(e.getMessage());
            }
        });
    }

    private Doctor fetchDoctorDetails(String doctorId) {
        if (isDevelopmentEnvironment()) {
            return new Doctor(
                    doctorId,
                    "John",
                    "Doe",
                    "doctorhungrycoders@gmail.com",
                    "1234567890",
                    "Cardiology",
                    10,
                    "ACTIVE"
            );
        }

        ResponseEntity<GenericResponse<Doctor>> responseEntity = restTemplate.exchange(
                doctorServiceUrl + "/" + doctorId,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<GenericResponse<Doctor>>() {}
        );

        GenericResponse<Doctor> getDoctorResponse = responseEntity.getBody();

        if (getDoctorResponse != null && getDoctorResponse.getData() != null) {
            return getDoctorResponse.getData();
        }

        throw new ResourceNotFoundException("Doctor not found with ID: " + doctorId);
    }

    private Patient fetchPatientDetails(String patientId) {
        if (isDevelopmentEnvironment()) {
            return new Patient(
                    patientId,
                    "Jane",
                    "Smith",
                    "sunibehera214@gmail.com",
                    "0987654321",
                    30
            );
        }

        ResponseEntity<GenericResponse<Patient>> responseEntity = restTemplate.exchange(
                patientServiceUrl + "/" + patientId,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<GenericResponse<Patient>>() {}
        );

        GenericResponse<Patient> getDoctorResponse = responseEntity.getBody();

        if (getDoctorResponse != null && getDoctorResponse.getData() != null) {
            return getDoctorResponse.getData();
        }

        throw new ResourceNotFoundException("Patient not found with ID: " + patientId);
    }

    private boolean isDevelopmentEnvironment() {
        return "dev".equalsIgnoreCase(environment);
    }
}
