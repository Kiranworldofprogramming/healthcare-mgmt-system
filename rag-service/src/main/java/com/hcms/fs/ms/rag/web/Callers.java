package com.hcms.fs.ms.rag.web;

import com.hcms.fs.ms.rag.AppException;
import com.hcms.fs.ms.rag.Caller;
import com.hcms.fs.ms.rag.Caller.Role;
import org.springframework.security.oauth2.jwt.Jwt;

final class Callers {

    private Callers() {
    }

    static Caller of(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null) {
            throw new AppException(401, "Sign in again to use the knowledge page");
        }
        return new Caller(
                jwt.getSubject(), email, Role.valueOf(jwt.getClaimAsString("role")), jwt.getTokenValue());
    }
}
