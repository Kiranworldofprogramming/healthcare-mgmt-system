package com.hcms.fs.ms.pharmacy.web;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.Caller;
import com.hcms.fs.ms.pharmacy.Caller.Role;
import org.springframework.security.oauth2.jwt.Jwt;

final class Callers {

    private Callers() {
    }

    static Caller of(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null) {
            // The token was issued before auth-service started to include the email.
            throw new AppException(401, "Sign in again to use the pharmacy");
        }
        return new Caller(
                jwt.getSubject(), email, Role.valueOf(jwt.getClaimAsString("role")), jwt.getTokenValue());
    }
}
