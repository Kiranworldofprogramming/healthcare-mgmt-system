package com.hcms.fs.ms.ai.config;

import static dev.langchain4j.model.chat.Capability.RESPONSE_FORMAT_JSON_SCHEMA;

import com.hcms.fs.ms.ai.AppException;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.TimeoutException;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import java.time.Duration;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The AI that AI_MODEL names, such as anthropic:claude-sonnet-5-5. */
public class AiModel {

    private static final Logger logger = LoggerFactory.getLogger(AiModel.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(55);
    private static final int RETRIES = 1;
    // Claude stops after 1024 tokens unless told otherwise, which would cut off a long report.
    private static final int MAX_ANSWER_TOKENS = 8000;

    private final ChatModel model;

    /** @param name company:model, or empty to leave the assistant off */
    public AiModel(String name, String apiKey, String baseUrl) {
        this.model = name.isBlank() || (apiKey.isBlank() && !name.startsWith("ollama:"))
                ? null
                : create(name, apiKey, baseUrl.isBlank() ? null : baseUrl);
    }

    /** Runs a request to the AI, and turns its many kinds of failure into one message. */
    public <T> T ask(Function<ChatModel, T> request) {
        if (model == null) {
            throw new AppException(503, "The assistant is not set up yet. Add AI_MODEL and AI_API_KEY to .env.");
        }
        try {
            return request.apply(model);
        } catch (RuntimeException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof AppException problem) {
                    throw problem;
                }
                if (cause instanceof TimeoutException) {
                    throw new AppException(504, "The assistant took too long to answer. Try again.");
                }
            }
            // Only the kind of error: its message can repeat what the patient wrote.
            logger.error("AI request failed: {} {}", e.getClass().getSimpleName(), statusOf(e));
            throw new AppException(502, "The assistant could not answer. Try again in a minute.");
        }
    }

    private static String statusOf(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpException http) {
                return "HTTP " + http.statusCode();
            }
        }
        return "";
    }

    // With a JSON schema, the AI company makes sure that a document's answer has the right shape.
    private static ChatModel create(String name, String apiKey, String baseUrl) {
        String[] parts = name.split(":", 2);
        String modelName = parts.length == 2 ? parts[1] : "";
        return switch (parts[0]) {
            case "anthropic" -> AnthropicChatModel.builder()
                    .apiKey(apiKey).baseUrl(baseUrl).modelName(modelName)
                    .maxTokens(MAX_ANSWER_TOKENS).timeout(TIMEOUT).maxRetries(RETRIES)
                    .supportedCapabilities(RESPONSE_FORMAT_JSON_SCHEMA)
                    .build();
            case "openai" -> OpenAiChatModel.builder()
                    .apiKey(apiKey).baseUrl(baseUrl).modelName(modelName)
                    .timeout(TIMEOUT).maxRetries(RETRIES)
                    .supportedCapabilities(RESPONSE_FORMAT_JSON_SCHEMA).strictJsonSchema(true)
                    .build();
            case "google", "google_genai" -> GoogleAiGeminiChatModel.builder()
                    .apiKey(apiKey).baseUrl(baseUrl).modelName(modelName)
                    .timeout(TIMEOUT).maxRetries(RETRIES)
                    .supportedCapabilities(RESPONSE_FORMAT_JSON_SCHEMA)
                    .build();
            case "ollama" -> OllamaChatModel.builder()
                    .baseUrl(baseUrl == null ? "http://host.docker.internal:11434" : baseUrl)
                    .modelName(modelName)
                    .timeout(TIMEOUT).maxRetries(RETRIES)
                    .supportedCapabilities(RESPONSE_FORMAT_JSON_SCHEMA)
                    .build();
            default -> throw new IllegalStateException(
                    "AI_MODEL must start with anthropic:, openai:, google: or ollama:, not " + name);
        };
    }
}
