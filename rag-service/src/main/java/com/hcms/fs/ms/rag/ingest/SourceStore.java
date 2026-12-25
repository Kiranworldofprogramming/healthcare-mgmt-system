package com.hcms.fs.ms.rag.ingest;

import com.hcms.fs.ms.rag.Check;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The list of documents. Their text is in the vector store. */
public class SourceStore {

    private final JdbcClient jdbc;
    private final JsonMapper json = new JsonMapper();

    public SourceStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
        jdbc.sql("""
                CREATE TABLE IF NOT EXISTS sources (
                    id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    audience TEXT NOT NULL,
                    status TEXT NOT NULL,
                    fingerprint TEXT,
                    parts INT NOT NULL,
                    checks TEXT NOT NULL,
                    uploaded_by TEXT NOT NULL,
                    uploaded_at TIMESTAMPTZ NOT NULL)
                """).update();
    }

    public void save(Source s) {
        jdbc.sql("""
                INSERT INTO sources VALUES
                    (:id, :title, :audience, :status, :fingerprint, :parts, :checks, :uploadedBy, :uploadedAt)
                ON CONFLICT (id) DO UPDATE SET status = :status, fingerprint = :fingerprint, parts = :parts,
                    checks = :checks
                """)
                .param("id", s.id())
                .param("title", s.title())
                .param("audience", s.audience().name())
                .param("status", s.status().name())
                .param("fingerprint", s.fingerprint())
                .param("parts", s.parts())
                .param("checks", json.writeValueAsString(s.checks()))
                .param("uploadedBy", s.uploadedBy())
                .param("uploadedAt", Timestamp.from(s.uploadedAt()))
                .update();
    }

    /** Newest first. */
    public List<Source> findAll() {
        return jdbc.sql("SELECT * FROM sources ORDER BY uploaded_at DESC").query(this::read).list();
    }

    public Optional<Source> findById(String id) {
        return jdbc.sql("SELECT * FROM sources WHERE id = :id").param("id", id).query(this::read).optional();
    }

    public boolean isReady(String fingerprint) {
        return jdbc.sql("SELECT count(*) FROM sources WHERE fingerprint = :fingerprint AND status = 'READY'")
                .param("fingerprint", fingerprint).query(Integer.class).single() > 0;
    }

    public void delete(String id) {
        jdbc.sql("DELETE FROM sources WHERE id = :id").param("id", id).update();
    }

    private Source read(ResultSet row, int number) throws SQLException {
        return new Source(row.getString("id"), row.getString("title"), Audience.valueOf(row.getString("audience")),
                Source.Status.valueOf(row.getString("status")), row.getString("fingerprint"), row.getInt("parts"),
                json.readValue(row.getString("checks"), new TypeReference<List<Check>>() {
                }),
                row.getString("uploaded_by"), row.getTimestamp("uploaded_at").toInstant());
    }
}
