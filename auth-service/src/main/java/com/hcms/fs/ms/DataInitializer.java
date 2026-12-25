package com.hcms.fs.ms;

import com.hcms.fs.ms.model.Role;
import com.hcms.fs.ms.model.UserRole;
import com.hcms.fs.ms.payload.request.SignupRequest;
import com.hcms.fs.ms.repository.RoleRepository;
import com.hcms.fs.ms.services.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.bson.Document;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true", matchIfMissing = true)
public class DataInitializer {

    @Autowired
    private AuthService authService;

    @Bean
    public CommandLineRunner initializeData(RoleRepository roleRepository,
                                            MongoTemplate mongoTemplate) {
        return args -> {
            if (!mongoTemplate.collectionExists("roles")
                    || mongoTemplate.findAll
                    (Role.class, "roles").isEmpty()) {

                Role adminRole = new Role(UserRole.ROLE_ADMIN);
                roleRepository.save(adminRole);
                System.out.println("Created ROLE_ADMIN");

                Role doctorRole = new Role(UserRole.ROLE_DOCTOR);
                roleRepository.save(doctorRole);
                System.out.println("Created ROLE_DOCTOR");

                Role patientRole = new Role(UserRole.ROLE_PATIENT);
                roleRepository.save(patientRole);
                System.out.println("Created ROLE_PATIENT");
            } else {
                System.out.println("Roles already exist. Skipping role creation.");
            }

            if (!mongoTemplate.collectionExists("users")) {
                SignupRequest adminUser = new SignupRequest(
                        "admin",
                        "noreplyhungrycoders@gmail.com",
                        new HashSet<>(List.of("admin")),
                        "admin123"
                );
                SignupRequest doctorUser = new SignupRequest(
                        "doctor",
                        "doctorhungrycoders@gmail.com",
                        new HashSet<>(List.of("doctor")),
                        "doctor123"
                );
                SignupRequest patientUser = new SignupRequest(
                        "patient",
                        "patienthungrycoders@gmail.com",
                        new HashSet<>(List.of("patient")),
                        "patient123"
                );

                authService.registerUser(adminUser, true);
                authService.registerUser(doctorUser, true);
                authService.registerUser(patientUser, true);
            } else {
                System.out.println("Users already exist. Skipping user creation.");
            }

            if (!mongoTemplate.collectionExists("doctors")) {
                Document doctor = new Document()
                        .append("firstName", "Sample")
                        .append("lastName", "Doctor")
                        .append("email", "doctorhungrycoders@gmail.com")
                        .append("phone", "123456789")
                        .append("speciality", "Gynic, General Medicine")
                        .append("yearsOfExperience", 4)
                        .append("status", "AVAILABLE")
                        .append("_id", UUID.randomUUID().toString());
                mongoTemplate.insert(doctor, "doctors");
                System.out.println("Inserted sample doctor data.");
            } else {
                System.out.println("Doctors collection already exists. Skipping insertion.");
            }

            if (!mongoTemplate.collectionExists("patients")) {
                Document patient = new Document()
                        .append("firstName", "Sample")
                        .append("lastName", "Patient")
                        .append("email", "patienthungrycoders@gmail.com")
                        .append("phone", "123456789")
                        .append("age", 30)
                        .append("_id", UUID.randomUUID().toString());
                mongoTemplate.insert(patient, "patients");
                System.out.println("Inserted sample patient data.");
            } else {
                System.out.println("Patients collection already exists. Skipping insertion.");
            }

            System.out.println("Data initialization complete!");
        };
    }
}
