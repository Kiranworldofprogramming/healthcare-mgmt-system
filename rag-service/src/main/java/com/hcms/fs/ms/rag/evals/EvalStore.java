package com.hcms.fs.ms.rag.evals;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

public class EvalStore {

    private final JdbcClient jdbc;
    private final JsonMapper json = new JsonMapper();

    public EvalStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
        jdbc.sql("""
                CREATE TABLE IF NOT EXISTS eval_cases (
                    id TEXT PRIMARY KEY,
                    question TEXT NOT NULL,
                    source_id TEXT REFERENCES sources ON DELETE CASCADE,
                    expected_text TEXT,
                    position BIGINT GENERATED ALWAYS AS IDENTITY)
                """).update();
        jdbc.sql("CREATE TABLE IF NOT EXISTS eval_report (id INT PRIMARY KEY, report TEXT NOT NULL)").update();
    }

    public List<EvalCase> cases() {
        return jdbc.sql("SELECT id, question, source_id, expected_text FROM eval_cases ORDER BY position")
                .query((row, n) -> new EvalCase(
                        row.getString(1), row.getString(2), row.getString(3), row.getString(4)))
                .list();
    }

    public void add(EvalCase c) {
        jdbc.sql("INSERT INTO eval_cases (id, question, source_id, expected_text) VALUES (?, ?, ?, ?)")
                .params(c.id(), c.question(), c.sourceId(), c.expectedText()).update();
    }

    public void delete(String id) {
        jdbc.sql("DELETE FROM eval_cases WHERE id = ?").param(id).update();
    }

    public Optional<EvalReport> report() {
        return jdbc.sql("SELECT report FROM eval_report").query(String.class).optional()
                .map(text -> json.readValue(text, EvalReport.class));
    }

    /** Keeps only the latest. */
    public void save(EvalReport report) {
        jdbc.sql("INSERT INTO eval_report VALUES (1, ?) ON CONFLICT (id) DO UPDATE SET report = excluded.report")
                .param(json.writeValueAsString(report)).update();
    }
}
