package com.hcms.fs.ms.repository;

import com.hcms.fs.ms.model.Doctor;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.UUID;

public interface DoctorRepository extends MongoRepository<Doctor, UUID> {

    Optional<Doctor> findByEmail(String name);
}
