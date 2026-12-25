package com.hcms.fs.ms.ai.hospital;

interface Person {

    String firstName();

    String lastName();

    default String fullName() {
        return firstName().trim() + " " + lastName().trim();
    }
}
