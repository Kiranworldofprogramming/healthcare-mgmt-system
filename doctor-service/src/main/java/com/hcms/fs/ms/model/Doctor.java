package com.hcms.fs.ms.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.util.UUID;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@ToString
@Document(value = "doctors")
public class Doctor {

    @Id
    @Field(targetType = FieldType.STRING)
    private UUID id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String speciality;
    private Integer yearsOfExperience;
    private DoctorStatus status;

}
