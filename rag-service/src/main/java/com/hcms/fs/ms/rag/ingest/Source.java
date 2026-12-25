package com.hcms.fs.ms.rag.ingest;

import com.hcms.fs.ms.rag.Check;
import java.time.Instant;
import java.util.List;

/**
 * An uploaded document. The file itself is never kept.
 *
 * @param fingerprint of its text without personal details, to spot the same document twice
 * @param parts       how many pieces of it can be searched
 */
public record Source(
        String id, String title, Audience audience, Status status, String fingerprint, int parts,
        List<Check> checks, String uploadedBy, Instant uploadedAt) {

    public enum Status {
        CHECKING,
        READY,
        /** A check failed, so nothing of it was stored. */
        REFUSED
    }

    Source finish(Status status, String fingerprint, int parts, List<Check> checks) {
        return new Source(id, title, audience, status, fingerprint, parts, List.copyOf(checks), uploadedBy,
                uploadedAt);
    }
}
