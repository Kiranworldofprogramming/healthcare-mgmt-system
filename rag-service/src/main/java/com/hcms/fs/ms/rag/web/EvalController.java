package com.hcms.fs.ms.rag.web;

import com.hcms.fs.ms.rag.evals.EvalCase;
import com.hcms.fs.ms.rag.evals.EvalReport;
import com.hcms.fs.ms.rag.evals.EvalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rag/evals")
public class EvalController {

    /** @param report the latest one, or null */
    public record Overview(boolean running, List<EvalCase> cases, EvalReport report) {
    }

    public record CaseRequest(
            @NotBlank(message = "must not be blank")
            @Size(max = 500, message = "must be 500 characters or less") String question,
            String sourceId,
            @Size(min = 1, max = 100, message = "must be 1 to 100 characters") String expectedText) {
    }

    private final EvalService evals;

    public EvalController(EvalService evals) {
        this.evals = evals;
    }

    @GetMapping
    public ApiResponse<Overview> overview() {
        return ApiResponse.of("Fetched evals successfully",
                new Overview(evals.isRunning(), evals.cases(), evals.report()));
    }

    @PostMapping("/cases")
    public ApiResponse<EvalCase> add(@Valid @RequestBody CaseRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.of("Test question added", evals.add(
                request.question(), request.sourceId(), request.expectedText(), Callers.of(jwt)));
    }

    @DeleteMapping("/cases/{id}")
    public ApiResponse<Void> delete(@PathVariable String id) {
        evals.delete(id);
        return ApiResponse.of("Test question deleted", null);
    }

    @PostMapping("/run")
    public ApiResponse<Void> run(@AuthenticationPrincipal Jwt jwt) {
        evals.run(Callers.of(jwt));
        return ApiResponse.of("The evals have started", null);
    }
}
