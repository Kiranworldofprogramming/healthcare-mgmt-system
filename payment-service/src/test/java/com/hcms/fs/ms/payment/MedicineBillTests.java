package com.hcms.fs.ms.payment;

import static com.hcms.fs.ms.payment.Bills.medicineBill;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hcms.fs.ms.payment.config.PaymentConfig;
import com.hcms.fs.ms.payment.config.SecurityConfig;
import com.hcms.fs.ms.payment.web.PaymentController;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = PaymentController.class, properties = {
    "jwt.secret=" + MedicineBillTests.SECRET, "payment.mode=demo", "MONGO_URI=mongodb://localhost:1/none"})
@Import({SecurityConfig.class, PaymentConfig.class})
class MedicineBillTests {

    static final String SECRET = "dGVzdC1vbmx5LXNlY3JldC10aGF0LWlzLWxvbmctZW5vdWdoLTEyMw==";

    private static final String URL = "/api/v1/payments/medicines";
    private static final String SALE = "7d9f8c1e-1b1a-4a58-9d0c-2f0e5d3b6a11";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PaymentStore store;

    private ResultActions send(String role, MockHttpServletRequestBuilder request) throws Exception {
        var claims = JwtClaimsSet.builder().subject("someone").claim("role", role).claim("email", "me@example.com")
                .expiresAt(Instant.now().plusSeconds(60)).build();
        String token = new NimbusJwtEncoder(new ImmutableSecret<>(Base64.getDecoder().decode(SECRET)))
                .encode(JwtEncoderParameters.from(JwsHeader.with(HS256).build(), claims)).getTokenValue();
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private static MockHttpServletRequestBuilder create(long amount) {
        // The fields that PaymentClient in pharmacy-service sends.
        return post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                {"saleId": "%s", "patientName": "Jane Smith", "patientEmail": "jane@example.com",
                "doctorName": null, "description": "Medicines: 2 x Aspirin", "amount": %d}""".formatted(SALE, amount));
    }

    @Test
    void billsASale() throws Exception {
        when(store.insert(any())).thenReturn(true);
        send("ROLE_ADMIN", create(12_000)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saleId").value(SALE))
                .andExpect(jsonPath("$.data.amount").value(12_000))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void returnsTheBillThatIsAlreadyThere() throws Exception {
        when(store.insert(any())).thenReturn(false);
        when(store.findActiveBySaleId(SALE)).thenReturn(Optional.of(medicineBill("old", SALE)));
        send("ROLE_ADMIN", create(12_000)).andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value("old"));
    }

    @Test
    void findsTheBillOrSaysThereIsNone() throws Exception {
        send("ROLE_ADMIN", get(URL + "/" + SALE)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value((Object) null));
        when(store.findActiveBySaleId(SALE)).thenReturn(Optional.of(medicineBill("b1", SALE)));
        send("ROLE_ADMIN", get(URL + "/" + SALE)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("b1"));
    }

    @Test
    void refusesOtherRolesAndBadAmounts() throws Exception {
        send("ROLE_PATIENT", create(12_000)).andExpect(status().isForbidden());
        send("ROLE_PATIENT", get(URL + "/" + SALE)).andExpect(status().isForbidden());
        send("ROLE_ADMIN", create(99)).andExpect(status().isBadRequest());
        verifyNoInteractions(store);
    }
}
