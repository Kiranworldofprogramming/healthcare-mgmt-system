package com.hcms.fs.ms.rag.evals;

/**
 * A question with a known result.
 *
 * @param sourceId     the document that has the answer, or null if the service must not answer
 * @param expectedText words that must be in the answer, or null
 */
public record EvalCase(String id, String question, String sourceId, String expectedText) {
}
