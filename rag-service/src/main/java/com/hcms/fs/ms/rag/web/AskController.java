package com.hcms.fs.ms.rag.web;

import com.hcms.fs.ms.rag.Caller;
import com.hcms.fs.ms.rag.Caller.Role;
import com.hcms.fs.ms.rag.RateLimiter;
import com.hcms.fs.ms.rag.ask.Answer;
import com.hcms.fs.ms.rag.ask.AnswerService;
import com.hcms.fs.ms.rag.ask.AnswerService.Turn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rag/ask")
public class AskController {

    public record Earlier(
            @NotNull(message = "must be provided") Boolean fromPerson,
            @NotBlank(message = "must not be blank")
            @Size(max = 4000, message = "must be 4000 characters or less") String text) {
    }

    public record Question(
            @NotBlank(message = "must not be blank")
            @Size(max = 1000, message = "must be 1000 characters or less") String question,
            @NotNull(message = "must be provided")
            @Size(max = 10, message = "must be 10 or fewer") List<@Valid Earlier> history) {
    }

    private final AnswerService answers;
    private final RateLimiter limiter;

    public AskController(AnswerService answers, RateLimiter limiter) {
        this.answers = answers;
        this.limiter = limiter;
    }

    @PostMapping
    public ApiResponse<Answer> ask(@Valid @RequestBody Question request, @AuthenticationPrincipal Jwt jwt) {
        Caller caller = Callers.of(jwt);
        limiter.check(caller.username());
        List<Turn> history = request.history().stream().map(e -> new Turn(e.fromPerson(), e.text())).toList();
        boolean staff = caller.role() != Role.ROLE_PATIENT;
        return ApiResponse.of("Answered", answers.ask(request.question(), history, staff).answer());
    }
}
