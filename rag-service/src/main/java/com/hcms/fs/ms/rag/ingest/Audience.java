package com.hcms.fs.ms.rag.ingest;

/** Who may get answers from a document. */
public enum Audience {
    EVERYONE,
    /** Admins and doctors */
    STAFF
}
