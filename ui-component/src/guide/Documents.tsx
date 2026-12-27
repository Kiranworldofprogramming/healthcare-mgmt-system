import { useState } from "react";
import { FileText } from "lucide-react";
import { api } from "../api";
import { formValues } from "../forms";
import { dateAndTime, plural } from "../format";
import { useAction, useLoad } from "../hooks";
import type { GuideDocument } from "../types";
import { ConfirmDialog, Dialog, ErrorNote, Field, Loaded, useToast } from "../ui";
import Checks from "./Checks";
import { usePolling } from "./usePolling";

const MAX_FILE_BYTES = 8 * 1024 * 1024;
const statusLabels: Record<GuideDocument["status"], string> = {
  CHECKING: "Checking",
  READY: "Ready",
  REFUSED: "Not stored",
};

function UploadDialog({ onSaved, onClose }: { onSaved: () => void; onClose: () => void }) {
  const { busy, error, run } = useAction();
  const [file, setFile] = useState<File | null>(null);
  return (
    <Dialog title="Add a document" onClose={onClose}>
      <form
        onSubmit={(e) => {
          const value = formValues(e);
          void run(async () => {
            if (!file) throw new Error("Choose a file.");
            if (file.size > MAX_FILE_BYTES) {
              throw new Error("This file is too large. Upload one of 8 MB or less.");
            }
            await api.addGuideDocument(file, value("title"), value("audience"));
            onSaved();
          });
        }}
      >
        <p>
          Add policies, guides and general information. Names, phone numbers, emails, addresses and ID numbers
          are removed before anything is stored. Never add a patient's report or record.
        </p>
        <Field
          label="File"
          type="file"
          accept="application/pdf,text/plain,.md"
          onChange={(e) => setFile(e.target.files?.[0] ?? null)}
          hint="A PDF or text file. Save a Word document as a PDF first."
        />
        <Field
          label="Title"
          name="title"
          maxLength={100}
          autoComplete="off"
          hint="Shown under answers, for example Visitor policy"
        />
        <div className="field">
          <label htmlFor="guide-audience">Who may get answers from it</label>
          <select id="guide-audience" name="audience" defaultValue="STAFF">
            <option value="STAFF">Doctors and admins</option>
            <option value="EVERYONE">Everyone, patients included</option>
          </select>
        </div>
        <ErrorNote>{error}</ErrorNote>
        <div className="actions">
          <button className="button primary" disabled={busy}>
            Check and add
          </button>
        </div>
      </form>
    </Dialog>
  );
}

export default function Documents() {
  const toast = useToast();
  const state = useLoad(api.guideDocuments);
  const [adding, setAdding] = useState(false);
  const [deleting, setDeleting] = useState<GuideDocument | null>(null);
  usePolling((state.data ?? []).some((d) => d.status === "CHECKING"), state.reload);

  return (
    <>
      <div className="pharmacy-tools">
        <button className="button primary" onClick={() => setAdding(true)}>
          Add a document
        </button>
      </div>
      <Loaded {...state}>
        {(documents) => (
          <>
            {documents.length === 0 && (
              <p className="empty">No documents yet. The guide cannot answer until you add one.</p>
            )}
            <ul className="slips">
              {documents.map((d) => {
                const failed = d.checks.filter((c) => !c.passed);
                return (
                  <li key={d.id} className="card">
                    <div className="card-head">
                      <span className="avatar">
                        <FileText aria-hidden />
                      </span>
                      <div>
                        <h2>{d.title}</h2>
                        <p>
                          {d.audience === "STAFF" ? "Doctors and admins" : "Everyone"},{" "}
                          {dateAndTime(d.uploadedAt)}
                          {d.status === "READY" && `, ${plural(d.parts, "searchable part")}`}
                        </p>
                      </div>
                      <span className="status" data-guide={d.status}>
                        {statusLabels[d.status]}
                      </span>
                    </div>
                    {d.status === "CHECKING" && (
                      <p>Removing personal details and running the checks. This can take some minutes.</p>
                    )}
                    {failed.length > 0 && <Checks checks={failed} />}
                    {d.status === "READY" && (
                      <details>
                        <summary>See the {d.checks.length} checks it passed</summary>
                        <Checks checks={d.checks} />
                      </details>
                    )}
                    {d.status !== "CHECKING" && (
                      <div className="row-actions">
                        <button onClick={() => setDeleting(d)}>Delete</button>
                      </div>
                    )}
                  </li>
                );
              })}
            </ul>
          </>
        )}
      </Loaded>
      {adding && (
        <UploadDialog
          onSaved={() => {
            setAdding(false);
            toast("Document sent. The checks are running.");
            state.reload();
          }}
          onClose={() => setAdding(false)}
        />
      )}
      {deleting && (
        <ConfirmDialog
          title="Delete this document?"
          confirmLabel="Delete document"
          cancelLabel="Keep document"
          onClose={() => setDeleting(null)}
          onConfirm={async () => {
            await api.deleteGuideDocument(deleting.id);
            setDeleting(null);
            toast("Document deleted");
            state.reload();
          }}
        >
          {deleting.status === "READY"
            ? `The guide will no longer answer from ${deleting.title}. Its test questions are deleted too.`
            : "Nothing of this document was stored. This only takes it off the list."}
        </ConfirmDialog>
      )}
    </>
  );
}
