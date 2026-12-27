package com.hcms.fs.ms.controller;

import com.hcms.fs.ms.model.Appointment;
import com.hcms.fs.ms.payload.request.AppointmentRequest;
import com.hcms.fs.ms.service.AppointmentService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(originPatterns = "*", allowedHeaders = "*")
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private static final Logger logger = LoggerFactory.getLogger(AppointmentController.class);

    @Autowired
    private AppointmentService appointmentService;


    @PostMapping("/create")
    public ResponseEntity<String> bookAppointment(@Valid @RequestBody AppointmentRequest appointmentRequest) {
        logger.info("Booking appointment: {}", appointmentRequest);
        try {
            String result = appointmentService.bookAppointment(appointmentRequest);
            logger.info("Appointment booked successfully: {}", result);
            return ResponseEntity.ok("Appointment booked successfully. ID: " + result);
        } catch (Exception e) {
            logger.error("Error booking appointment: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body("Unable to book appointment.");
        }
    }

    @GetMapping("/doctor/{doctorId}")
    public ResponseEntity<?> getAppointmentsByDoctorId(@PathVariable String doctorId) {
        logger.info("Fetching appointments for doctor ID: {}", doctorId);
        try {
            List<Appointment> appointments = appointmentService.getByDoctorId(doctorId);
            logger.info("Appointments fetched successfully for doctor ID: {}", doctorId);
            return ResponseEntity.ok(appointments);
        } catch (Exception e) {
            logger.error("Error fetching appointments for doctor ID {}: {}", doctorId, e.getMessage(), e);
            return ResponseEntity.internalServerError().body("Unable to fetch appointments.");
        }
    }

    @GetMapping("/patient/{patientId}")
    public ResponseEntity<?> getAppointmentsByPatientId(@PathVariable String patientId) {
        logger.info("Fetching appointments for patient ID: {}", patientId);
        try {
            return ResponseEntity.ok(appointmentService.getByPatientId(patientId));
        } catch (Exception e) {
            logger.error("Error fetching appointments for patient ID {}: {}", patientId, e.getMessage(), e);
            return ResponseEntity.internalServerError().body("Unable to fetch appointments.");
        }
    }

    /** patient-service calls this when an admin deletes a patient. The gateway lets only admins call it. */
    @PostMapping("/patient/{patientId}/cancel-upcoming")
    public ResponseEntity<String> cancelUpcoming(@PathVariable String patientId) {
        try {
            int cancelled = appointmentService.cancelUpcoming(patientId);
            logger.info("Cancelled {} upcoming appointments for patient ID: {}", cancelled, patientId);
            return ResponseEntity.ok("Appointments cancelled: " + cancelled);
        } catch (Exception e) {
            logger.error("Error cancelling appointments for patient ID {}: {}", patientId, e.getMessage(), e);
            return ResponseEntity.internalServerError().body("Unable to cancel appointments.");
        }
    }

    @GetMapping("/all")
    public ResponseEntity<?> getAllAppointments() {
        logger.info("Fetching all appointments.");
        try {
            List<Appointment> appointments = appointmentService.getAllAppointments();
            logger.info("All appointments fetched successfully.");
            return ResponseEntity.ok(appointments);
        } catch (Exception e) {
            logger.error("Error fetching all appointments: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body("Unable to fetch appointments.");
        }
    }

    @PutMapping
    public ResponseEntity<String> updateAppointment(@Valid @RequestBody AppointmentRequest appointmentRequest) {
        logger.info("Updating appointment: {}", appointmentRequest);
        try {
            String result = appointmentService.updateAppointment(appointmentRequest);
            logger.info("Appointment updated successfully: {}", result);
            return ResponseEntity.ok("Appointment updated successfully. ID: " + result);
        } catch (Exception e) {
            logger.error("Error updating appointment: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body("Unable to update appointment.");
        }
    }

}
