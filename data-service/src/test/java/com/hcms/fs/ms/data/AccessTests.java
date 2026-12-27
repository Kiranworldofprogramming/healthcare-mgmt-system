package com.hcms.fs.ms.data;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hcms.fs.ms.data.config.SecurityConfig;
import com.hcms.fs.ms.data.load.ImportService;
import com.hcms.fs.ms.data.web.DataController;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Only admins get in, with real tokens. */
@WebMvcTest(controllers = DataController.class, properties = "jwt.secret=" + AccessTests.SECRET)
@Import(SecurityConfig.class)
class AccessTests {

    static final String SECRET = "dGVzdC1vbmx5LXNlY3JldC10aGF0LWlzLWxvbmctZW5vdWdoLTEyMw==";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ImportService imports;

    private static String token(String role) throws Exception {
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .subject("someone").claim("role", role)
                .expirationTime(new Date(System.currentTimeMillis() + 60_000)).build());
        jwt.sign(new MACSigner(Base64.getDecoder().decode(SECRET)));
        return "Bearer " + jwt.serialize();
    }

    @Test
    void onlyAdminsMayLoadFiles() throws Exception {
        var file = new MockMultipartFile("files", "a.csv", "text/csv", "a".getBytes());
        mvc.perform(multipart("/api/v1/data/files").file(file)).andExpect(status().isUnauthorized());
        for (String role : new String[] {"ROLE_DOCTOR", "ROLE_PATIENT"}) {
            mvc.perform(multipart("/api/v1/data/files").file(file).header("Authorization", token(role)))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/data/samples").header("Authorization", token(role)))
                    .andExpect(status().isForbidden());
        }
        verify(imports, never()).load(any(), any());
        mvc.perform(multipart("/api/v1/data/files").file(file).header("Authorization", token("ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void doesNotServeOtherFiles() throws Exception {
        mvc.perform(get("/api/v1/data/samples/application").header("Authorization", token("ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }
}
