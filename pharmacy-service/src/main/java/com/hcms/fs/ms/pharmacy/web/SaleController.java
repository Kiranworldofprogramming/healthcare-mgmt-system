package com.hcms.fs.ms.pharmacy.web;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.Caller;
import com.hcms.fs.ms.pharmacy.sale.Sale;
import com.hcms.fs.ms.pharmacy.sale.SaleService;
import com.hcms.fs.ms.pharmacy.sale.SaleService.NewLine;
import com.hcms.fs.ms.pharmacy.sale.SaleStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
@RequestMapping("/api/v1/pharmacy/sales")
public class SaleController {

    /** @param item which line of the prescription this is for, counting from 0, or null */
    public record LineRequest(
            @NotNull(message = "must be provided") UUID medicineId,
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be at least 1")
            @Max(value = 2000, message = "must be 2000 or less") Integer quantity,
            Integer item) {
    }

    /** Needs a prescription, or a patient for a sale without one. */
    public record SaleRequest(
            UUID prescriptionId,
            UUID patientId,
            @NotEmpty(message = "must not be empty")
            @Size(max = 30, message = "must be 30 or fewer") List<@Valid LineRequest> lines) {
    }

    /** @param billed only set when the sale is created. False means that its bill must be tried again. */
    public record SaleView(
            String id, String prescriptionId, String patientName, String doctorName, List<Sale.Line> lines,
            long total, SaleStatus status, Instant createdAt, Instant handedOverAt, Boolean billed) {

        static SaleView of(Sale s, Boolean billed) {
            return new SaleView(s.id(), s.prescriptionId(), s.patientName(), s.doctorName(), s.lines(),
                    s.total(), s.status(), s.createdAt(), s.handedOverAt(), billed);
        }
    }

    private final SaleService sales;

    public SaleController(SaleService sales) {
        this.sales = sales;
    }

    @GetMapping
    public ApiResponse<List<SaleView>> list(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Fetched orders successfully",
                sales.list(Callers.of(jwt)).stream().map(s -> SaleView.of(s, null)).toList());
    }

    @PostMapping
    public ApiResponse<SaleView> create(
            @Valid @RequestBody SaleRequest request, @AuthenticationPrincipal Jwt jwt) {
        if ((request.prescriptionId() == null) == (request.patientId() == null)) {
            throw AppException.invalid("Choose either a prescription or a patient");
        }
        Caller caller = Callers.of(jwt);
        List<NewLine> lines = request.lines().stream()
                .map(l -> new NewLine(l.medicineId().toString(), l.quantity(), l.item()))
                .toList();
        var created = request.prescriptionId() != null
                ? sales.sellPrescribed(request.prescriptionId().toString(), lines, caller)
                : sales.sellOverCounter(request.patientId().toString(), lines, caller);
        return ApiResponse.of("Medicines set aside", SaleView.of(created.sale(), created.billed()));
    }

    @PostMapping("/{id}/bill")
    public ApiResponse<SaleView> bill(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Bill created", SaleView.of(sales.bill(id, Callers.of(jwt)), true));
    }

    @PostMapping("/{id}/hand-over")
    public ApiResponse<SaleView> handOver(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Medicines handed over", SaleView.of(sales.handOver(id, Callers.of(jwt)), null));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<SaleView> cancel(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Order cancelled", SaleView.of(sales.cancel(id, Callers.of(jwt)), null));
    }
}
