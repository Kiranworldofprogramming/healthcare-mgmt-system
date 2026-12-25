package com.hcms.fs.ms.rag.ingest;

import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The pieces of text that answers are found in. */
public class KnowledgeBase {

    public static final String SOURCE_ID = "source_id";
    public static final String TITLE = "title";
    public static final String PAGE = "page";
    private static final String AUDIENCE = "audience";

    private final VectorStore vectors;
    private final JdbcClient jdbc;

    public KnowledgeBase(VectorStore vectors, JdbcClient jdbc) {
        this.vectors = vectors;
        this.jdbc = jdbc;
    }

    /** Stores the parts of a document. Either all of them are stored or none. */
    void add(Source source, List<Document> parts) {
        for (Document part : parts) {
            part.getMetadata().put(SOURCE_ID, source.id());
            part.getMetadata().put(TITLE, source.title());
            part.getMetadata().put(AUDIENCE, source.audience().name());
        }
        try {
            vectors.add(parts);
        } catch (RuntimeException e) {
            remove(source.id());
            throw e;
        }
    }

    void remove(String sourceId) {
        vectors.delete(new FilterExpressionBuilder().eq(SOURCE_ID, sourceId).build());
    }

    /** Limits a search to what a person may read. */
    public static Filter.Expression visibleTo(boolean staff) {
        var filter = new FilterExpressionBuilder();
        return staff
                ? filter.in(AUDIENCE, Audience.EVERYONE.name(), Audience.STAFF.name()).build()
                : filter.eq(AUDIENCE, Audience.EVERYONE.name()).build();
    }

    /** Everything that is stored, to check it for personal details. */
    public List<String> allText() {
        return jdbc.sql("SELECT content FROM vector_store").query(String.class).list();
    }
}
