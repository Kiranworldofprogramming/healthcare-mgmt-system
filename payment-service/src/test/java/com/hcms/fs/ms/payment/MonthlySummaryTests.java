package com.hcms.fs.ms.payment;

import static com.hcms.fs.ms.payment.Bills.bill;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hcms.fs.ms.payment.config.PaymentConfig;
import com.hcms.fs.ms.payment.config.SecurityConfig;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import com.hcms.fs.ms.payment.model.PaymentStatus;
import com.hcms.fs.ms.payment.web.PaymentController;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(controllers = PaymentController.class, properties = {
    "jwt.secret=" + MonthlySummaryTests.SECRET, "payment.mode=demo", "MONGO_URI=mongodb://localhost:1/none"})
@Import({SecurityConfig.class, PaymentConfig.class})
class MonthlySummaryTests {

    static final String SECRET = "dGVzdC1vbmx5LXNlY3JldC10aGF0LWlzLWxvbmctZW5vdWdoLTEyMw==";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PaymentStore store;

    private ResultActions summary(String role, String query) throws Exception {
        var claims = JwtClaimsSet.builder().subject("someone").claim("role", role).claim("email", "me@example.com")
                .expiresAt(Instant.now().plusSeconds(60)).build();
        String token = new NimbusJwtEncoder(new ImmutableSecret<>(Base64.getDecoder().decode(SECRET)))
                .encode(JwtEncoderParameters.from(JwsHeader.with(HS256).build(), claims)).getTokenValue();
        return mvc.perform(get("/api/v1/payments/summary" + query).header("Authorization", "Bearer " + token));
    }

    @Test
    void addsUpTheMonthInClinicTime() throws Exception {
        when(store.findPaidBetween(any(), any())).thenReturn(List.of(
                bill("1", PaymentStatus.PAID, PaymentMethod.CASH, 50_000, false, "2026-12-02T10:00:00Z"),
                bill("2", PaymentStatus.PAID, PaymentMethod.CASH, 25_050, false, "2026-12-03T10:00:00Z"),
                bill("3", PaymentStatus.PAID, PaymentMethod.UPI, 10_000, true, "2026-12-04T10:00:00Z")));

        summary("ROLE_ADMIN", "?month=2026-12").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month").value("2026-12"))
                .andExpect(jsonPath("$.data.total").value(85_050))
                .andExpect(jsonPath("$.data.payments").value(3))
                .andExpect(jsonPath("$.data.testAmount").value(10_000))
                .andExpect(jsonPath("$.data.byMethod.CASH").value(75_050))
                .andExpect(jsonPath("$.data.byMethod.UPI").value(10_000));

        // Midnight in India is 18:30 the day before in UTC.
        verify(store).findPaidBetween(
                Instant.parse("2026-11-30T18:30:00Z"), Instant.parse("2026-12-31T18:30:00Z"));
    }

    @Test
    void onlyAdminsCanSeeIt() throws Exception {
        summary("ROLE_PATIENT", "?month=2026-12").andExpect(status().isForbidden());
        summary("ROLE_DOCTOR", "?month=2026-12").andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/payments/summary?month=2026-12")).andExpect(status().isUnauthorized());
        verifyNoInteractions(store);
    }

    @Test
    void refusesABadMonth() throws Exception {
        summary("ROLE_ADMIN", "?month=December").andExpect(status().isBadRequest());
        summary("ROLE_ADMIN", "").andExpect(status().isBadRequest());
    }
}
