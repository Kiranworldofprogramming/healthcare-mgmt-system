package com.hcms.fs.ms.repository;

import com.hcms.fs.ms.model.Patient;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.UUID;

public interface PatientRepository extends MongoRepository<Patient, UUID> {
    Optional<Patient> findByEmail(String email);
}
