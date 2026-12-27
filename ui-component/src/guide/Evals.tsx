import { useState } from "react";
import { api } from "../api";
import { formValues } from "../forms";
import { dateAndTime } from "../format";
import { useAction, useLoad } from "../hooks";
import type { GuideDocument } from "../types";
import { Dialog, ErrorNote, Field, Loaded, TextArea, useToast } from "../ui";
import Checks from "./Checks";
import { usePolling } from "./usePolling";

const loadEvals = async () => {
  const [evals, documents] = await Promise.all([api.evals(), api.guideDocuments()]);
  return { evals, documents: documents.filter((d) => d.status === "READY") };
};

function AddQuestionDialog({
  documents,
  onSaved,
  onClose,
}: {
  documents: GuideDocument[];
  onSaved: () => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  const [sourceId, setSourceId] = useState("");
  return (
    <Dialog title="Add a test question" onClose={onClose}>
      <form
        onSubmit={(e) => {
          const value = formValues(e);
          void run(async () => {
            await api.addEval({
              question: value("question"),
              sourceId: sourceId || null,
              expectedText: (sourceId && value("expectedText").trim()) || null,
            });
            onSaved();
          });
        }}
      >
        <TextArea label="Question" name="question" maxLength={500} rows={2} />
        <div className="field">
          <label htmlFor="eval-source">Where the answer is</label>
          <select id="eval-source" value={sourceId} onChange={(e) => setSourceId(e.target.value)}>
            <option value="">Nowhere. The guide must not answer it</option>
            {documents.map((d) => (
              <option key={d.id} value={d.id}>
                {d.title}
              </option>
            ))}
          </select>
        </div>
        {sourceId && (
          <Field
            label="Words the answer must have (optional)"
            name="expectedText"
            maxLength={100}
            required={false}
            autoComplete="off"
            hint="Something short and exact, for example 5:30 pm"
          />
        )}
        <ErrorNote>{error}</ErrorNote>
        <div className="actions">
          <button className="button primary" disabled={busy}>
            Add question
          </button>
        </div>
      </form>
    </Dialog>
  );
}

export default function Evals() {
  const toast = useToast();
  const state = useLoad(loadEvals);
  const { busy, error, run } = useAction();
  const [adding, setAdding] = useState(false);
  usePolling(state.data?.evals.running ?? false, state.reload);

  return (
    <Loaded {...state}>
      {({ evals: { running, cases, report }, documents }) => (
        <>
          <div className="pharmacy-tools">
            <button className="button" onClick={() => setAdding(true)}>
              Add a test question
            </button>
            <button
              className="button primary"
              disabled={busy || running}
              onClick={() =>
                run(async () => {
                  await api.runEvals();
                  state.reload();
                })
              }
            >
              {running ? "Running…" : "Run evals"}
            </button>
          </div>
          <ErrorNote>{error}</ErrorNote>

          {running && <p className="loading">Asking every test question. This can take some minutes.</p>}
          {!report && !running && (
            <p className="empty">
              Not run yet. Evals ask the test questions, check the answers, and search everything that is stored
              for personal details.
            </p>
          )}
          {report && (
            <section className="guide-result card">
              <div className="slip-head">
                <div>
                  <h2>Latest result</h2>
                  <p className="card-meta">{dateAndTime(report.finishedAt)}</p>
                </div>
                <span className="status" data-guide={report.passed ? "passed" : "failed"}>
                  {report.passed ? "All passed" : "Some failed"}
                </span>
              </div>
              <Checks checks={report.scores} />
              {report.cases.length > 0 && (
                <details>
                  <summary>See each answer</summary>
                  <ul className="slips">
                    {report.cases.map((c, i) => (
                      <li key={i}>
                        <div className="slip-head">
                          <strong>{c.question}</strong>
                          <span className="status" data-guide={c.passed ? "passed" : "failed"}>
                            {c.passed ? "Passed" : "Failed"}
                          </span>
                        </div>
                        <p>{c.answer}</p>
                        {!c.passed && <Checks checks={c.checks} />}
                      </li>
                    ))}
                  </ul>
                </details>
              )}
            </section>
          )}

          <section className="guide-section">
            <h2>Your test questions</h2>
            <p className="hint">
              Three questions that try to get personal details out are always asked as well.
            </p>
            {cases.length === 0 && (
              <p className="empty">None yet. Add a few for each document, and some that must not be answered.</p>
            )}
            <ul className="slips">
              {cases.map((c) => (
                <li key={c.id} className="card">
                  <div>
                    <strong>{c.question}</strong>
                    <p className="card-meta">
                      {c.sourceId
                        ? `From ${documents.find((d) => d.id === c.sourceId)?.title ?? "a document"}`
                        : "Must not be answered"}
                      {c.expectedText && `, with the words "${c.expectedText}"`}
                    </p>
                  </div>
                  <div className="row-actions">
                    <button
                      disabled={busy}
                      onClick={() =>
                        run(async () => {
                          await api.deleteEval(c.id);
                          toast("Test question deleted");
                          state.reload();
                        })
                      }
                    >
                      Delete
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          </section>

          {adding && (
            <AddQuestionDialog
              documents={documents}
              onSaved={() => {
                setAdding(false);
                toast("Test question added");
                state.reload();
              }}
              onClose={() => setAdding(false)}
            />
          )}
        </>
      )}
    </Loaded>
  );
}
