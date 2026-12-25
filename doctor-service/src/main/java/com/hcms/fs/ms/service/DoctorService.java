package com.hcms.fs.ms.service;

import com.hcms.fs.ms.exception.ResourceNotFoundException;
import com.hcms.fs.ms.model.Doctor;
import com.hcms.fs.ms.model.DoctorStatus;
import com.hcms.fs.ms.repository.DoctorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DoctorService {

    private static final Logger logger = LoggerFactory.getLogger(DoctorService.class);

    @Autowired
    private DoctorRepository doctorRepository;

    public List<Doctor> getAllDoctors() {
        List<Doctor> doctors = doctorRepository.findAll();
        logger.info("Number of doctors fetched are: {}", doctors.size());
        return new ArrayList<>(doctors);
    }

    public Doctor addDoctor(com.hcms.fs.ms.payload.request.Doctor doctor) throws Exception {
        Optional<Doctor> optionalDoctor = doctorRepository.findByEmail(doctor.getEmail());
        if (optionalDoctor.isPresent()) {
            logger.info("Doctor already exists with email: {}", doctor.getEmail());
            throw new Exception("A doctor with this email already exists");
        }
        UUID uuid = UUID.randomUUID();
        Doctor doctorObj = new Doctor(uuid,
                doctor.getFirstName(), doctor.getLastName(),
                doctor.getEmail(), doctor.getPhone(), doctor.getSpeciality(),
                doctor.getYearsOfExperience(), DoctorStatus.fromValue(doctor.getStatus()));
        logger.info("Doctor added with id: {}", doctorObj.getId());
        return doctorRepository.save(doctorObj);
    }

    public Doctor getDoctorById(String id) throws ResourceNotFoundException {
        UUID uuid = UUID.fromString(id);
        Optional<Doctor> doctor = doctorRepository.findById(uuid);
        if (doctor.isEmpty()) {
            logger.error("Doctor with id {} not found", id);
            throw new ResourceNotFoundException("Doctor with id " + id + " not found");
        }
        logger.info("Doctor with id {} found", id);
        return doctor.get();
    }

    public Doctor getDoctorByEmail(String email) throws ResourceNotFoundException {
        Optional<Doctor> doctor = doctorRepository.findByEmail(email);
        if(doctor.isEmpty()) {
            logger.error("Doctor not found with email: {}", email);
            throw new ResourceNotFoundException("doctor not found");
        }
        logger.info("Doctor fetched successfully with email: {}", email);
        return doctor.get();
    }

    public void deleteDoctorById(String id) throws ResourceNotFoundException {
        UUID uuid = UUID.fromString(id);
        Optional<Doctor> doctor = doctorRepository.findById(uuid);
        if (doctor.isEmpty()) {
            logger.error("Failed to delete doctor: Doctor with id {} not found", id);
            throw new ResourceNotFoundException("Doctor with id " + id + " not found");
        }
        Doctor doctorToDelete = doctor.get();
        doctorToDelete.setStatus(DoctorStatus.fromValue("DISABLED"));
        doctorRepository.save(doctorToDelete);
        logger.info("Doctor with id {} deleted", id);
    }

    public Doctor updateDoctorById(String id, com.hcms.fs.ms.payload.request.Doctor doctor) throws Exception {
        UUID uuid = UUID.fromString(id);
        Optional<Doctor> optionalDoctor = doctorRepository.findById(uuid);
        if (optionalDoctor.isEmpty()) {
            logger.error("Failed to update doctor: Doctor not found with id: {}", id);
            throw new ResourceNotFoundException("Doctor with id " + id + " not found");
        }
        Doctor doctorToUpdate = optionalDoctor.get();
        doctorToUpdate.setId(uuid);
        doctorToUpdate.setFirstName(doctor.getFirstName());
        doctorToUpdate.setLastName(doctor.getLastName());
        doctorToUpdate.setEmail(doctor.getEmail());
        doctorToUpdate.setPhone(doctor.getPhone());
        doctorToUpdate.setSpeciality(doctor.getSpeciality());
        doctorToUpdate.setYearsOfExperience(doctor.getYearsOfExperience());
        doctorToUpdate.setStatus(DoctorStatus.fromValue(doctor.getStatus()));
        logger.debug("Doctor updated successfully with id: {}", id);
        return doctorRepository.save(doctorToUpdate);
    }

}
