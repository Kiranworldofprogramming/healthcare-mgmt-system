package com.hcms.fs.ms.pharmacy.web;

import com.hcms.fs.ms.pharmacy.medicine.Batch;
import com.hcms.fs.ms.pharmacy.medicine.Form;
import com.hcms.fs.ms.pharmacy.medicine.Medicine;
import com.hcms.fs.ms.pharmacy.medicine.MedicineService;
import com.hcms.fs.ms.pharmacy.medicine.MedicineService.Details;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pharmacy/medicines")
public class MedicineController {

    public record MedicineRequest(
            @NotBlank(message = "must not be blank")
            @Size(max = 80, message = "must be 80 characters or less") String name,
            @NotBlank(message = "must not be blank")
            @Size(max = 150, message = "must be 150 characters or less") String genericName,
            @NotBlank(message = "must not be blank")
            @Size(max = 50, message = "must be 50 characters or less") String strength,
            @NotNull(message = "must be provided") Form form,
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be at least 1")
            @Max(value = 1000, message = "must be 1000 or less") Integer packSize,
            @NotBlank(message = "must not be blank")
            @Size(max = 80, message = "must be 80 characters or less") String manufacturer,
            @NotNull(message = "must be provided") Boolean prescriptionOnly,
            @NotNull(message = "must be provided")
            @Min(value = 0, message = "must not be negative")
            @Max(value = 100_000, message = "must be 100000 or less") Integer reorderLevel,
            @NotNull(message = "must be provided") Boolean active) {

        Details details() {
            return new Details(name, genericName, strength, form, packSize, manufacturer, prescriptionOnly,
                    reorderLevel, active);
        }
    }

    /** @param mrp in paise for one pack */
    public record BatchRequest(
            @NotBlank(message = "must not be blank")
            @Size(max = 30, message = "must be 30 characters or less") String number,
            @NotNull(message = "must be provided")
            @Pattern(regexp = "20\\d\\d-(0[1-9]|1[0-2])", message = "must look like 2027-06") String expiry,
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be more than 0")
            @Max(value = 50_000_000, message = "must be 5,00,000 rupees or less") Long mrp,
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be at least 1")
            @Max(value = 100_000, message = "must be 100000 or less") Integer quantity) {
    }

    public record RemoveRequest(
            @NotNull(message = "must be provided")
            @Min(value = 1, message = "must be at least 1") Integer quantity) {
    }

    /**
     * What people may see of a medicine.
     *
     * @param available units that can be sold now
     * @param mrp       in paise for one pack, or null if there is no stock
     * @param batches   only for admins, otherwise null
     */
    public record MedicineView(
            String id, String name, String genericName, String strength, Form form, int packSize,
            String manufacturer, boolean prescriptionOnly, int reorderLevel, boolean active, int available,
            Long mrp, List<Batch> batches) {
    }

    private final MedicineService medicines;

    public MedicineController(MedicineService medicines) {
        this.medicines = medicines;
    }

    @GetMapping
    public ApiResponse<List<MedicineView>> list(@AuthenticationPrincipal Jwt jwt) {
        boolean admin = Callers.of(jwt).isAdmin();
        return ApiResponse.of("Fetched medicines successfully",
                medicines.list(admin).stream().map(m -> view(m, admin)).toList());
    }

    @PostMapping
    public ApiResponse<MedicineView> add(@Valid @RequestBody MedicineRequest request) {
        return ApiResponse.of("Medicine added", view(medicines.add(request.details()), true));
    }

    @PutMapping("/{id}")
    public ApiResponse<MedicineView> edit(@PathVariable String id, @Valid @RequestBody MedicineRequest request) {
        return ApiResponse.of("Medicine saved", view(medicines.edit(id, request.details()), true));
    }

    @PostMapping("/{id}/batches")
    public ApiResponse<MedicineView> receive(@PathVariable String id, @Valid @RequestBody BatchRequest request) {
        return ApiResponse.of("Stock added", view(medicines.receive(
                id, request.number().trim(), request.expiry(), request.mrp(), request.quantity()), true));
    }

    @PostMapping("/{id}/batches/{batchId}/remove")
    public ApiResponse<MedicineView> remove(
            @PathVariable String id, @PathVariable String batchId, @Valid @RequestBody RemoveRequest request) {
        return ApiResponse.of("Stock removed", view(medicines.remove(id, batchId, request.quantity()), true));
    }

    private MedicineView view(Medicine m, boolean admin) {
        String month = medicines.month();
        return new MedicineView(m.id(), m.name(), m.genericName(), m.strength(), m.form(), m.packSize(),
                m.manufacturer(), m.prescriptionOnly(), m.reorderLevel(), m.active(), m.available(month),
                m.price(month).orElse(null),
                admin ? m.batches().stream().filter(b -> b.quantity() > 0).toList() : null);
    }
}
