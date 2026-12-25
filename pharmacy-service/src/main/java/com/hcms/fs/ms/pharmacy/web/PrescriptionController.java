package com.hcms.fs.ms.pharmacy.web;

import com.hcms.fs.ms.pharmacy.prescription.Prescription;
import com.hcms.fs.ms.pharmacy.prescription.PrescriptionService;
import com.hcms.fs.ms.pharmacy.prescription.PrescriptionService.NewItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pharmacy/prescriptions")
public class PrescriptionController {

    public record ItemRequest(
            @NotNull(message = "must be provided") UUID medicineId,
            @NotBlank(message = "must not be blank")
            @Size(max = 200, message = "must be 200 characters or less") String directions,
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be at least 1")
            @Max(value = 365, message = "must be 365 or less") Integer days,
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be at least 1")
            @Max(value = 2000, message = "must be 2000 or less") Integer quantity,
            @NotNull(message = "must be provided") Boolean substituteAllowed) {
    }

    public record PrescriptionRequest(
            @NotNull(message = "must be provided") UUID doctorId,
            @NotNull(message = "must be provided") UUID appointmentId,
            @NotEmpty(message = "must not be empty")
            @Size(max = 15, message = "must be 15 or fewer") List<@Valid ItemRequest> items,
            @NotNull(message = "must be provided")
            @Size(max = 300, message = "must be 300 characters or less") String advice) {
    }

    public record PrescriptionView(
            String id, String appointmentId, String patientName, String doctorName,
            List<Prescription.Item> items, String advice, boolean cancelled, Instant createdAt) {

        static PrescriptionView of(Prescription p) {
            return new PrescriptionView(p.id(), p.appointmentId(), p.patientName(), p.doctorName(), p.items(),
                    p.advice(), p.cancelled(), p.createdAt());
        }
    }

    private final PrescriptionService prescriptions;

    public PrescriptionController(PrescriptionService prescriptions) {
        this.prescriptions = prescriptions;
    }

    @GetMapping
    public ApiResponse<List<PrescriptionView>> list(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Fetched prescriptions successfully",
                prescriptions.list(Callers.of(jwt)).stream().map(PrescriptionView::of).toList());
    }

    @PostMapping
    public ApiResponse<PrescriptionView> write(
            @Valid @RequestBody PrescriptionRequest request, @AuthenticationPrincipal Jwt jwt) {
        List<NewItem> items = request.items().stream()
                .map(i -> new NewItem(i.medicineId().toString(), i.directions(), i.days(), i.quantity(),
                        i.substituteAllowed()))
                .toList();
        return ApiResponse.of("Prescription saved", PrescriptionView.of(prescriptions.write(
                request.doctorId().toString(), request.appointmentId().toString(), items, request.advice(),
                Callers.of(jwt))));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<PrescriptionView> cancel(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Prescription cancelled",
                PrescriptionView.of(prescriptions.cancel(id, Callers.of(jwt))));
    }
}
