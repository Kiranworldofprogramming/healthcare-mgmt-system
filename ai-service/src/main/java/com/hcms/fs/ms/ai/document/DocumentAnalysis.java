package com.hcms.fs.ms.ai.document;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.langchain4j.model.output.structured.Description;
import java.util.List;
import java.util.Objects;

/** What a medical document says, in plain language. The AI must answer in exactly this shape. */
public record DocumentAnalysis(
        @JsonProperty(required = true)
        @Description("OTHER if it is not a medical report or prescription")
        Kind kind,
        @JsonProperty(required = true)
        @Description("Two to four plain sentences. No diagnosis")
        String summary,
        @JsonProperty(required = true)
        @Description("For a report. Otherwise empty")
        List<Finding> findings,
        @JsonProperty(required = true)
        @Description("For a prescription. Otherwise empty")
        List<Medicine> medicines,
        @JsonProperty(required = true)
        @Description("If the document itself marks something critical or urgent, say what. Otherwise empty")
        String promptAttention,
        @JsonProperty(required = true)
        @Description("Parts that could not be read")
        List<String> unreadable,
        @JsonProperty(required = true)
        @Description("Up to four useful questions to ask the doctor")
        List<String> questions) {

    public DocumentAnalysis {
        kind = Objects.requireNonNullElse(kind, Kind.OTHER);
        summary = text(summary);
        findings = Objects.requireNonNullElse(findings, List.of());
        medicines = Objects.requireNonNullElse(medicines, List.of());
        promptAttention = text(promptAttention);
        unreadable = Objects.requireNonNullElse(unreadable, List.of());
        questions = Objects.requireNonNullElse(questions, List.of());
    }

    public enum Kind {
        REPORT,
        PRESCRIPTION,
        OTHER
    }

    public enum Flag {
        LOW,
        NORMAL,
        HIGH,
        ABNORMAL,
        NOT_STATED
    }

    public record Finding(
            @JsonProperty(required = true)
            @Description("What was measured or observed, as printed")
            String name,
            @JsonProperty(required = true)
            @Description("The result with its unit, exactly as printed")
            String value,
            @JsonProperty(required = true)
            @Description("The normal range printed on the report, or empty")
            String referenceRange,
            @JsonProperty(required = true)
            @Description("Compare only with the printed range or the report's own mark. Otherwise NOT_STATED")
            Flag flag,
            @JsonProperty(required = true)
            @Description("One plain sentence on what this measures")
            String meaning) {

        public Finding {
            name = text(name);
            value = text(value);
            referenceRange = text(referenceRange);
            flag = Objects.requireNonNullElse(flag, Flag.NOT_STATED);
            meaning = text(meaning);
        }
    }

    public record Medicine(
            @JsonProperty(required = true)
            @Description("Exactly as written. Do not correct it to a medicine you know")
            String name,
            @JsonProperty(required = true)
            @Description("Dose, how often and how long, as written")
            String directions,
            @JsonProperty(required = true)
            @Description("What this medicine is generally used for, or empty if unsure")
            String purpose,
            @JsonProperty(required = true)
            @Description("True if any part of the name or dose is uncertain")
            boolean hardToRead) {

        public Medicine {
            name = text(name);
            directions = text(directions);
            purpose = text(purpose);
        }
    }

    private static String text(String value) {
        return Objects.requireNonNullElse(value, "");
    }
}
