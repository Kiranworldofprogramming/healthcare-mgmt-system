package com.hcms.fs.ms.payment.web;

import com.hcms.fs.ms.payment.PaymentException;
import com.hcms.fs.ms.payment.PaymentService;
import com.hcms.fs.ms.payment.PaymentService.Caller;
import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import com.hcms.fs.ms.payment.model.PaymentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    /** @param amount in paise, from 1 rupee to 5 lakh rupees */
    public record NewBill(
            @NotNull(message = "must be provided") UUID appointmentId,
            @NotNull(message = "must be provided") UUID patientId,
            @NotBlank(message = "must not be blank")
            @Size(max = 100, message = "must be 100 characters or less") String description,
            @NotNull(message = "must be provided")
            @Min(value = 100, message = "must be at least 1 rupee")
            @Max(value = 50_000_000, message = "must be 5,00,000 rupees or less") Long amount) {
    }

    public record CheckoutRequest(@NotNull(message = "must be CARD or UPI") PaymentMethod method) {
    }

    /** What people may see of a bill. */
    public record Bill(
            String id, String appointmentId, String appointmentTime, String patientName, String doctorName,
            String description, long amount, String currency, PaymentStatus status, PaymentMethod method,
            String receiptNumber, String reference, boolean refundDue, boolean test,
            Instant createdAt, Instant paidAt) {

        static Bill of(Payment p) {
            return new Bill(p.id(), p.appointmentId(), p.appointmentTime(), p.patientName(), p.doctorName(),
                    p.description(), p.amount(), p.currency(), p.status(), p.method(),
                    p.receiptNumber(), p.gatewayPaymentId(), p.refundDue(), p.test(),
                    p.createdAt(), p.paidAt());
        }
    }

    public record CheckoutDetails(String mode, String publicKey, String orderId, Bill bill) {
    }

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @GetMapping
    public ApiResponse<List<Bill>> list(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Fetched bills successfully",
                payments.list(caller(jwt)).stream().map(Bill::of).toList());
    }

    @PostMapping
    public ApiResponse<Bill> create(@Valid @RequestBody NewBill request, @AuthenticationPrincipal Jwt jwt) {
        Caller caller = caller(jwt);
        if (!caller.admin()) {
            throw new AccessDeniedException("Only admins create bills");
        }
        return bill("Bill created", payments.createBill(request.patientId().toString(),
                request.appointmentId().toString(), request.description(), request.amount(), caller));
    }

    @PostMapping("/{id}/cash")
    public ApiResponse<Bill> cash(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return bill("Cash recorded", payments.recordCash(id, caller(jwt)));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Bill> cancel(@PathVariable String id) {
        return bill("Bill cancelled", payments.cancel(id));
    }

    @PostMapping("/{id}/checkout")
    public ApiResponse<CheckoutDetails> checkout(
            @PathVariable String id, @Valid @RequestBody CheckoutRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        var checkout = payments.checkout(id, request.method(), caller(jwt));
        return ApiResponse.of("Checkout ready", new CheckoutDetails(
                checkout.mode(), checkout.publicKey(), checkout.orderId(), Bill.of(checkout.bill())));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<Bill> confirm(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return bill("Payment checked", payments.confirm(id, caller(jwt)));
    }

    @PostMapping("/{id}/demo-pay")
    public ApiResponse<Bill> demoPay(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return bill("Test payment completed", payments.payDemo(id, caller(jwt)));
    }

    private static ApiResponse<Bill> bill(String message, Payment payment) {
        return ApiResponse.of(message, Bill.of(payment));
    }

    private static Caller caller(Jwt jwt) {
        boolean admin = "ROLE_ADMIN".equals(jwt.getClaimAsString("role"));
        String email = jwt.getClaimAsString("email");
        if (email == null) {
            // The token was issued before auth-service started to include the email.
            throw new PaymentException(401, "Sign in again to see payments");
        }
        return new Caller(jwt.getSubject(), email, admin, jwt.getTokenValue());
    }
}
