package com.hcms.fs.ms.pharmacy;

/** Who is asking, taken from the login token. */
public record Caller(String username, String email, Role role, String token) {

    public enum Role {
        ROLE_ADMIN,
        ROLE_DOCTOR,
        ROLE_PATIENT
    }

    public boolean isAdmin() {
        return role == Role.ROLE_ADMIN;
    }
}
