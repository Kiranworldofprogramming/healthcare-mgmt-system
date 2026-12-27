package com.hcms.fs.ms;

import com.hcms.fs.ms.model.Role;
import com.hcms.fs.ms.model.User;
import com.hcms.fs.ms.model.UserRole;
import com.hcms.fs.ms.repository.RoleRepository;
import com.hcms.fs.ms.repository.UserRepository;
import com.hcms.fs.ms.security.jwt.JwtUtils;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PasswordEncoder passwords;
    @Autowired
    private JwtUtils jwtUtils;
    @MockitoBean
    private UserRepository users;
    @MockitoBean
    private RoleRepository roles;
    @MockitoSpyBean
    private MongoTemplate mongo;

    @BeforeEach
    void setUp() {
        User admin = new User("admin", "admin@example.com", passwords.encode("Secret#1"));
        admin.setRoles(Set.of(new Role(UserRole.ROLE_ADMIN)));
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin));
        for (UserRole role : UserRole.values()) {
            when(roles.findByName(role)).thenReturn(Optional.of(new Role(role)));
        }
        doReturn(false).when(mongo).exists(any(Query.class), eq("patients"));
    }

    private ResultActions signUp(String role, String authorization) throws Exception {
        var request = post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                {"username": "newuser", "email": "New@Example.com", "password": "Secret#1", "roles": ["%s"]}"""
                .formatted(role));
        return mvc.perform(authorization == null ? request : request.header("Authorization", authorization));
    }

    private ResultActions signIn(String password) throws Exception {
        return mvc.perform(post("/api/auth/signin").contentType(MediaType.APPLICATION_JSON).content("""
                {"username": "admin", "password": "%s"}""".formatted(password)));
    }

    private String adminToken() throws Exception {
        return JsonPath.read(signIn("Secret#1").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    @Test
    void tokenHasWhatTheOtherServicesRead() throws Exception {
        String token = adminToken();
        String claims = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        assertEquals("admin", JsonPath.read(claims, "$.sub"));
        assertEquals("ROLE_ADMIN", JsonPath.read(claims, "$.role"));
        assertEquals("admin@example.com", JsonPath.read(claims, "$.email"));
        assertEquals("admin", jwtUtils.getUsernameFromJwtToken(token));
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        signIn("wrong").andExpect(status().isUnauthorized());
    }

    @Test
    void anyoneCanSignUpAsPatientOnly() throws Exception {
        signUp("patient", null).andExpect(status().isOk());
        verify(users).save(any());
    }

    @Test
    void strangersCannotCreateStaffLogins() throws Exception {
        signUp("admin", null).andExpect(status().isForbidden());
        signUp("doctor", null).andExpect(status().isForbidden());
        verify(users, never()).save(any());
    }

    @Test
    void adminsCanCreateStaffLogins() throws Exception {
        signUp("doctor", "Bearer " + adminToken()).andExpect(status().isOk());
        verify(users).save(any());
    }

    @Test
    void takenUsernameIsRefused() throws Exception {
        when(users.existsByUsername("newuser")).thenReturn(true);
        // The website reads this text to try another username.
        signUp("patient", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Error: Username is already taken"));
    }

    @Test
    void strangersCannotClaimAnExistingPatientRecord() throws Exception {
        doReturn(true).when(mongo).exists(any(Query.class), eq("patients"));
        signUp("patient", null).andExpect(status().isBadRequest());
        verify(users, never()).save(any());
        signUp("patient", "Bearer " + adminToken()).andExpect(status().isOk());
    }

    private static User userWith(UserRole role) {
        User user = new User("someone", "jane@example.com", "hash");
        user.setRoles(Set.of(new Role(role)));
        return user;
    }

    @Test
    void adminsCanDeletePatientLoginsButNotStaffLogins() throws Exception {
        User patient = userWith(UserRole.ROLE_PATIENT);
        when(users.findAllByEmail("jane@example.com"))
                .thenReturn(List.of(patient, userWith(UserRole.ROLE_DOCTOR), userWith(UserRole.ROLE_ADMIN)));
        mvc.perform(delete("/api/auth/patient-login/Jane@Example.com")
                .header("Authorization", "Bearer " + adminToken())).andExpect(status().isOk());
        verify(users).deleteAll(List.of(patient));
    }

    @Test
    void othersCannotDeleteLogins() throws Exception {
        mvc.perform(delete("/api/auth/patient-login/jane@example.com")).andExpect(status().isUnauthorized());
        User patient = new User("jane", "jane@example.com", passwords.encode("Secret#1"));
        patient.setRoles(Set.of(new Role(UserRole.ROLE_PATIENT)));
        when(users.findByUsername("jane")).thenReturn(Optional.of(patient));
        String token = JsonPath.read(mvc.perform(post("/api/auth/signin").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "jane", "password": "Secret#1"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        mvc.perform(delete("/api/auth/patient-login/jane@example.com").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        verify(users, never()).deleteAll(any());
    }
}
