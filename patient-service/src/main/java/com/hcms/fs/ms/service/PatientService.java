package com.hcms.fs.ms.service;

import com.hcms.fs.ms.client.PatientCleanup;
import com.hcms.fs.ms.exception.ResourceNotFoundException;
import com.hcms.fs.ms.model.Patient;
import com.hcms.fs.ms.repository.PatientRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class PatientService {

    private static final Logger logger = LoggerFactory.getLogger(PatientService.class);

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private PatientCleanup cleanup;

    public List<Patient> getAllPatients() {
        List<Patient> patientList = patientRepository.findAll();
        logger.debug("Number of patients fetched: {}", patientList.size());
        return new ArrayList<>(patientList);
    }

    public Patient addPatient(com.hcms.fs.ms.payload.request.Patient patient) throws Exception {
        Optional<Patient> optionalPatient = patientRepository.findByEmail(patient.getEmail());
        if (optionalPatient.isPresent()) {
            logger.error("Failed to add patient: A patient with email {} already exists", patient.getEmail());
            throw new Exception("A patient with this email already exists");
        }
        UUID generatedId = UUID.randomUUID();
        Patient patientEntity = new Patient(generatedId,
                patient.getFirstName(), patient.getLastName(),
                patient.getEmail(), patient.getPhone(), patient.getAge());
        logger.debug("Saved patient with id: {}", generatedId);
        return patientRepository.save(patientEntity);
    }

    public Patient getPatientById(String id) throws ResourceNotFoundException {
        Optional<Patient> patient = patientRepository.findById(UUID.fromString(id));
        if (patient.isEmpty()) {
            logger.error("Doctor not found with id: {}", id);
            throw new ResourceNotFoundException("patient not found");
        }
        logger.info("Doctor fetched successfully with id: {}", id);
        return patient.get();
    }

    public Patient getPatientByEmail(String email) throws ResourceNotFoundException {
        Optional<Patient> patient = patientRepository.findByEmail(email);
        if (patient.isEmpty()) {
            logger.error("Doctor not found with email: {}", email);
            throw new ResourceNotFoundException("patient not found");
        }
        logger.info("Doctor fetched successfully with email: {}", email);
        return patient.get();
    }

    public Patient updatePatientById(String id, com.hcms.fs.ms.payload.request.Patient patient) throws ResourceNotFoundException {
        UUID uuid = UUID.fromString(id);

        Optional<Patient> existingDoctor = patientRepository.findById(uuid);
        if (existingDoctor.isEmpty()) {
            logger.error("Failed to update patient: Doctor not found with id: {}", id);
            throw new ResourceNotFoundException("Doctor not found with id: " + id);
        }

        Patient patientToUpdate = existingDoctor.get();
        patientToUpdate.setId(uuid);
        patientToUpdate.setFirstName(patient.getFirstName());
        patientToUpdate.setLastName(patient.getLastName());
        patientToUpdate.setEmail(patient.getEmail());
        patientToUpdate.setPhone(patient.getPhone());
        patientToUpdate.setAge(patient.getAge());

        logger.debug("Updated patient with id: {}", id);
        return patientRepository.save(patientToUpdate);
    }

    public void deletePatientById(String id, String authorization) {
        delete(patientRepository.findById(UUID.fromString(id)), authorization);
    }

    public void deletePatientByEmail(String email, String authorization) {
        delete(patientRepository.findByEmail(email), authorization);
    }

    /** Deletes the record last, so that if another service fails the admin can simply try again. */
    private void delete(Optional<Patient> found, String authorization) {
        Patient patient = found.orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        cleanup.deleteLogin(patient.getEmail(), authorization);
        cleanup.cancelUpcomingAppointments(patient.getId(), authorization);
        patientRepository.deleteById(patient.getId());
        logger.info("Patient deleted successfully with id: {}", patient.getId());
    }
}
