package com.hcms.fs.ms.controller;


import com.hcms.fs.ms.model.UserRole;
import com.hcms.fs.ms.payload.request.LoginRequest;
import com.hcms.fs.ms.payload.request.SignupRequest;
import com.hcms.fs.ms.payload.response.JwtResponse;
import com.hcms.fs.ms.payload.response.MessageResponse;
import com.hcms.fs.ms.services.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/signin")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        JwtResponse jwtResponse = authService.authenticateUser(loginRequest);
        return ResponseEntity.ok(jwtResponse);
    }

    /** Anyone can sign up as a patient. Only an admin can create the other logins. */
    @PostMapping("/signup")
    public ResponseEntity<?> registerUser(
            @Valid @RequestBody SignupRequest signupRequest, Authentication authentication) {
        boolean byAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> UserRole.ROLE_ADMIN.name().equals(authority.getAuthority()));
        if (!byAdmin && !signupRequest.roles().equals(Set.of("patient"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new MessageResponse("Error: Only an admin can create this login"));
        }
        MessageResponse response = authService.registerUser(signupRequest, byAdmin);

        if (response.message().startsWith("Error:")) {
            return ResponseEntity.badRequest().body(response);
        }
        return ResponseEntity.ok(response);
    }

    /** patient-service calls this when an admin deletes a patient. Succeeds if there is no login. */
    @DeleteMapping("/patient-login/{email}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> deletePatientLogin(@PathVariable String email) {
        authService.deletePatientLogin(email);
        return ResponseEntity.ok(new MessageResponse("Login deleted successfully"));
    }
}
