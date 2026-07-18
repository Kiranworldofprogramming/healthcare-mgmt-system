package com.hcms.fs.ms.repository;

import com.hcms.fs.ms.model.Appointment;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.UUID;

public interface AppointmentRepo extends MongoRepository<Appointment, UUID> {

    @Query("{'doctor.id': ?0}")
    List<Appointment> findByDoctorId(String doctorId, Sort sort);

    @Query("{'patient.id': ?0}")
    List<Appointment> findByPatientId(String patientId, Sort sort);

    List<Appointment> findAllByOrderByAppointmentTimeAsc();
}
