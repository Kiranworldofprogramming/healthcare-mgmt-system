
package com.hcms.fs.ms.model;

import lombok.*;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class Patient {

    private String id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private Integer age;

}