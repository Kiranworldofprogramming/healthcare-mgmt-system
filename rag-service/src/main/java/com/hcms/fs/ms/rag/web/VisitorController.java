package com.hcms.fs.ms.rag.web;

import com.hcms.fs.ms.rag.RateLimiter;
import com.hcms.fs.ms.rag.ask.Answer;
import com.hcms.fs.ms.rag.ask.AnswerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answers people who have not signed in, from the documents for everyone. Anyone on the internet can call
 * this, so all visitors share one limit, which caps the cost. The limits start again when the service does.
 */
@RestController
@RequestMapping("/api/v1/rag/visitors/ask")
public class VisitorController {

    /** Has no earlier turns: they cost more, and could put words in the AI's mouth. */
    public record VisitorQuestion(
            @NotBlank(message = "must not be blank")
            @Size(max = 300, message = "must be 300 characters or less") String question) {
    }

    private static final String ALL_VISITORS = "visitors";

    private final AnswerService answers;
    private final RateLimiter limiter;

    public VisitorController(
            AnswerService answers,
            @Value("${rag.visitors.per-minute}") int perMinute,
            @Value("${rag.visitors.per-day}") int perDay) {
        this.answers = answers;
        this.limiter = new RateLimiter(perMinute, perDay);
    }

    @PostMapping
    public ApiResponse<Answer> ask(@Valid @RequestBody VisitorQuestion request) {
        limiter.check(ALL_VISITORS);
        return ApiResponse.of("Answered", answers.ask(request.question(), List.of(), false).answer());
    }
}
