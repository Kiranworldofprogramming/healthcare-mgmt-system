package com.hcms.fs.ms.rag.evals;

import com.hcms.fs.ms.rag.Check;
import java.time.Instant;
import java.util.List;

/** @param scores one for each kind of eval */
public record EvalReport(Instant finishedAt, boolean passed, List<Check> scores, List<CaseResult> cases) {

    /** @param answer what the person would have seen */
    public record CaseResult(String question, boolean passed, String answer, List<Check> checks) {
    }
}
