package com.hcms.fs.ms.ai.web;

import com.hcms.fs.ms.ai.AppException;
import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.Caller.Role;
import com.hcms.fs.ms.ai.RateLimiter;
import com.hcms.fs.ms.ai.assistant.AssistantService;
import com.hcms.fs.ms.ai.assistant.AssistantService.Message;
import com.hcms.fs.ms.ai.assistant.AssistantService.Reply;
import com.hcms.fs.ms.ai.document.DocumentAnalysis;
import com.hcms.fs.ms.ai.document.DocumentService;
import com.hcms.fs.ms.ai.document.DocumentService.Language;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    /** Written in lower case because that is how the website sends them. */
    public enum Sender {
        user,
        assistant
    }

    public record ChatMessage(
            @NotNull(message = "must be user or assistant") Sender role,
            @NotBlank(message = "must not be blank")
            @Size(max = 8000, message = "must be 8000 characters or less") String content) {
    }

    public record ChatRequest(
            @NotEmpty(message = "must not be empty")
            @Size(max = 30, message = "must be 30 or fewer") List<@Valid ChatMessage> messages) {
    }

    private final AssistantService assistant;
    private final DocumentService documents;
    private final RateLimiter limiter;

    public AiController(AssistantService assistant, DocumentService documents, RateLimiter limiter) {
        this.assistant = assistant;
        this.documents = documents;
        this.limiter = limiter;
    }

    @PostMapping("/chat")
    public ApiResponse<Reply> chat(@Valid @RequestBody ChatRequest request, @AuthenticationPrincipal Jwt jwt) {
        Caller caller = caller(jwt);
        List<ChatMessage> messages = request.messages();
        if (messages.get(messages.size() - 1).role() != Sender.user) {
            throw new AppException(400, "The last message must be from the user");
        }
        limiter.check(caller.username());
        return ApiResponse.of("Answered", assistant.reply(caller, messages.stream()
                .map(m -> new Message(m.role() == Sender.user, m.content()))
                .toList()));
    }

    @PostMapping(path = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocumentAnalysis> readDocument(
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "") String question,
            @RequestParam(defaultValue = "English") Language language,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        Caller caller = caller(jwt);
        if (question.length() > 500) {
            throw new AppException(400, "The question must be 500 characters or less");
        }
        limiter.check(caller.username());
        return ApiResponse.of("Document read", documents.analyse(file.getBytes(), question, language));
    }

    private static Caller caller(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null) {
            // The token was issued before auth-service started to include the email.
            throw new AppException(401, "Sign in again to use the assistant");
        }
        return new Caller(
                jwt.getSubject(), email, Role.valueOf(jwt.getClaimAsString("role")), jwt.getTokenValue());
    }
}
