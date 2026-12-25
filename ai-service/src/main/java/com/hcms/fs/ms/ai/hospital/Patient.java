package com.hcms.fs.ms.ai.hospital;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Patient(String id, String firstName, String lastName, int age) implements Person {
}
