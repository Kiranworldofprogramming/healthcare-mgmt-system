package com.hcms.fs.ms.services;

import com.hcms.fs.ms.model.Role;
import com.hcms.fs.ms.model.User;
import com.hcms.fs.ms.model.UserRole;
import com.hcms.fs.ms.payload.request.LoginRequest;
import com.hcms.fs.ms.payload.request.SignupRequest;
import com.hcms.fs.ms.payload.response.JwtResponse;
import com.hcms.fs.ms.payload.response.MessageResponse;
import com.hcms.fs.ms.repository.RoleRepository;
import com.hcms.fs.ms.repository.UserRepository;
import com.hcms.fs.ms.security.jwt.JwtUtils;
import com.hcms.fs.ms.security.services.UserDetailsImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.security.authentication.AuthenticationManager;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;


    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private MongoTemplate mongoTemplate;


    public JwtResponse authenticateUser(LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.username(), loginRequest.password())
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        return new JwtResponse(jwt, userDetails.getId(), userDetails.getUsername(), userDetails.getEmail(), roles);
    }

    public MessageResponse registerUser(SignupRequest signUpRequest, boolean byAdmin) {
        String email = signUpRequest.email().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsername(signUpRequest.username())) {
            return new MessageResponse("Error: Username is already taken");
        }

        if (userRepository.existsByEmail(email)) {
            return new MessageResponse("Error: Email is already in use");
        }

        // A login opens the patient record with the same email, so strangers must not claim an existing one.
        if (!byAdmin && mongoTemplate.exists(Query.query(Criteria.where("email").is(email)), "patients")) {
            return new MessageResponse(
                    "Error: A patient with this email already exists. Ask the front desk for your login.");
        }

        User user = new User(signUpRequest.username(), email, passwordEncoder.encode(signUpRequest.password()));

        Set<String> strRoles = signUpRequest.roles();
        Set<Role> roles = new HashSet<>();

        if (strRoles == null) {
            Role userRole = roleRepository.findByName(UserRole.ROLE_PATIENT)
                    .orElseThrow(() -> new RuntimeException("Role not found"));
            roles.add(userRole);
        } else {
            strRoles.forEach(role -> {
                switch (role) {
                    case "admin":
                        Role adminRole = roleRepository.findByName(UserRole.ROLE_ADMIN)
                                .orElseThrow(() -> new RuntimeException("Role not found"));
                        roles.add(adminRole);
                        break;
                    case "doctor":
                        Role doctorRole = roleRepository.findByName(UserRole.ROLE_DOCTOR)
                                .orElseThrow(() -> new RuntimeException("Role not found"));
                        roles.add(doctorRole);
                        break;
                    default:
                        Role userRole = roleRepository.findByName(UserRole.ROLE_PATIENT)
                                .orElseThrow(() -> new RuntimeException("Role not found"));
                        roles.add(userRole);
                }
            });
        }
        user.setRoles(roles);
        userRepository.save(user);

        return new MessageResponse("User registered successfully");
    }

    /** Leaves staff logins alone, because a doctor or admin can have a patient record too. */
    public void deletePatientLogin(String email) {
        List<User> logins = userRepository.findAllByEmail(email.toLowerCase(Locale.ROOT)).stream()
                .filter(user -> user.getRoles().stream().allMatch(role -> role.getRole() == UserRole.ROLE_PATIENT))
                .toList();
        userRepository.deleteAll(logins);
    }
}
