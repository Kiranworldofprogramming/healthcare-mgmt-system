package com.hcms.fs.ms.payload.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.hcms.fs.ms.model.DoctorStatus;
import com.hcms.fs.ms.utils.ValidEnum;
import jakarta.validation.constraints.*;
import lombok.*;

import java.io.Serializable;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Data
public class Doctor implements Serializable {

    @NotBlank
    @Size(max = 15, message = "shouldn't be greater than 15 characters")
    private String firstName;

    @NotBlank
    @Size(max = 15, message = "shouldn't be greater than 15 characters")
    private String lastName;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String phone;

    @NotBlank
    @Size(max = 200, message = "must be 200 characters or less")
    @JsonAlias("specialty")
    private String speciality;

    @NotNull(message = "must be provided")
    @Min(value = 0L, message = "must be positive")
    private Integer yearsOfExperience;

    @NotNull(message = "must be provided")
    @ValidEnum(message = "must be valid", enumClass = DoctorStatus.class)
    private String status;

}
