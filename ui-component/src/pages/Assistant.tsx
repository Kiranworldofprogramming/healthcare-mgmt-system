import { useEffect, useRef, useState } from "react";
import { ArrowUpRight, CalendarPlus, FileText, Paperclip, Stethoscope, X } from "lucide-react";
import { api } from "../api";
import { useUser } from "../auth";
import { NewLoginDialog } from "../forms";
import { dateAndTime, fullName, plural } from "../format";
import { useAction } from "../hooks";
import type { ChatMessage, DocumentAnalysis, NewLogin, Proposal, User } from "../types";
import { ErrorNote, Logo } from "../ui";

const MAX_FILE_BYTES = 8 * 1024 * 1024;
const HISTORY = 20;

type Entry =
  | { from: "person"; text: string; fileName?: string }
  | { from: "assistant"; text: string; proposals: Proposal[] }
  | { from: "document"; analysis: DocumentAnalysis };

const examples: Record<User["role"], string[]> = {
  ROLE_ADMIN: [
    "Which doctors are taking appointments?",
    "Add a new doctor",
    "Book an appointment for a patient",
    "How much did patients pay this month?",
    "Which medicines with paracetamol are in stock?",
  ],
  ROLE_DOCTOR: [
    "What appointments do I have coming up?",
    "Which doctors treat heart conditions?",
    "What does the label of warfarin say about aspirin?",
  ],
  ROLE_PATIENT: [
    "Which doctor should I see for a skin rash?",
    "Book an appointment for me",
    "What will my prescription cost here?",
  ],
};

/** The analysis as text, so that the person can ask about it afterwards. */
function describe(a: DocumentAnalysis) {
  const lines = [
    `I read the uploaded ${a.kind === "OTHER" ? "document" : a.kind.toLowerCase()}. ${a.summary}`,
    ...a.findings.map((f) => `${f.name}: ${f.value} (range ${f.referenceRange || "not printed"}, ${flagLabels[f.flag] ?? "not marked"})`),
    ...a.medicines.map((m) => `${m.name}: ${m.directions}${m.hardToRead ? " (hard to read)" : ""}`),
  ];
  return lines.join("\n").slice(0, 8000);
}

/** The recent conversation, starting with something the person said. */
function historyOf(entries: Entry[]): ChatMessage[] {
  const messages = entries.map((e): ChatMessage => {
    if (e.from === "document") return { role: "assistant", content: describe(e.analysis) };
    if (e.from === "assistant") return { role: "assistant", content: e.text.slice(0, 8000) };
    const text = e.fileName ? `(Uploaded a document) ${e.text}`.trim() : e.text;
    return { role: "user", content: text };
  });
  const recent = messages.slice(-HISTORY);
  return recent.slice(recent.findIndex((m) => m.role === "user"));
}

function ProposalCard({ proposal }: { proposal: Proposal }) {
  const { busy, error, run } = useAction();
  const [state, setState] = useState<"open" | "saved" | "dismissed">("open");
  const [login, setLogin] = useState<{ name: string; login: NewLogin } | null>(null);
  const isDoctor = proposal.kind === "doctor";

  const rows: [string, string][] =
    proposal.kind === "doctor"
      ? [
          ["Name", `Dr. ${fullName(proposal.doctor)}`],
          ["Speciality", proposal.doctor.speciality],
          ["Experience", plural(proposal.doctor.yearsOfExperience, "year")],
          ["Email", proposal.doctor.email],
          ["Phone", proposal.doctor.phone],
        ]
      : [
          ["Patient", proposal.patientName],
          ["Doctor", `Dr. ${proposal.doctorName}, ${proposal.speciality}`],
          ["When", dateAndTime(proposal.appointmentTime)],
          ["Reason", proposal.notes],
        ];

  const save = () =>
    run(async () => {
      if (proposal.kind === "doctor") {
        const added = await api.addDoctor(proposal.doctor);
        setLogin({ name: `Dr. ${fullName(added.person)}`, login: added.login });
      } else {
        const { patientId, doctorId, appointmentTime, notes } = proposal;
        await api.book({ id: patientId }, { doctorId, appointmentTime, notes });
      }
      setState("saved");
    });

  return (
    <section className="proposal" aria-label={isDoctor ? "New doctor" : "New appointment"}>
      <h3>
        {isDoctor ? <Stethoscope aria-hidden /> : <CalendarPlus aria-hidden />}
        {isDoctor ? "New doctor" : "New appointment"}
      </h3>
      <dl className="details">
        {rows.map(([label, value]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
      <ErrorNote>{error}</ErrorNote>
      {state === "open" && (
        <div className="actions">
          <button className="button primary" disabled={busy} onClick={save}>
            {isDoctor ? "Add doctor" : "Request appointment"}
          </button>
          <button className="button" disabled={busy} onClick={() => setState("dismissed")}>
            Discard
          </button>
        </div>
      )}
      {state !== "open" && (
        <p className="status" data-proposal={state} role="status">
          {state === "dismissed"
            ? "Discarded"
            : isDoctor
              ? "Doctor added"
              : "Request sent to the doctor"}
        </p>
      )}
      {login && <NewLoginDialog {...login} onClose={() => setLogin(null)} />}
    </section>
  );
}

const flagLabels: Record<string, string> = {
  LOW: "Low",
  NORMAL: "Normal",
  HIGH: "High",
  ABNORMAL: "Abnormal",
};

function AnalysisCard({ analysis: a }: { analysis: DocumentAnalysis }) {
  return (
    <section className="analysis bubble" aria-label="What the document says">
      {a.promptAttention && (
        <p className="error-note">
          <strong>Marked as urgent in the document:</strong> {a.promptAttention} Contact a doctor now.
        </p>
      )}
      <p>{a.summary}</p>
      {a.findings.length > 0 && (
        <ul className="readings">
          {a.findings.map((f, i) => (
            <li key={i}>
              <div>
                <strong>{f.name}</strong>
                <p>{f.meaning}</p>
              </div>
              <div className="reading-value">
                <strong>{f.value}</strong>
                {f.referenceRange && <p>Range {f.referenceRange}</p>}
              </div>
              {flagLabels[f.flag] && (
                <span className="status" data-flag={f.flag}>
                  {flagLabels[f.flag]}
                </span>
              )}
            </li>
          ))}
        </ul>
      )}
      {a.medicines.length > 0 && (
        <ul className="readings">
          {a.medicines.map((m, i) => (
            <li key={i}>
              <div>
                <strong>{m.name}</strong>
                <p>{m.purpose}</p>
              </div>
              <div className="reading-value">{m.directions}</div>
              {m.hardToRead && (
                <span className="status" data-flag="HIGH">
                  Hard to read
                </span>
              )}
            </li>
          ))}
        </ul>
      )}
      {a.unreadable.length > 0 && (
        <p>
          <strong>Could not read:</strong> {a.unreadable.join(", ")}
        </p>
      )}
      {a.questions.length > 0 && (
        <>
          <h3>Questions for your doctor</h3>
          <ul className="questions">
            {a.questions.map((q) => (
              <li key={q}>{q}</li>
            ))}
          </ul>
        </>
      )}
      <p className="hint">
        AI can misread documents. Check names, values and doses against the original, and do not change any
        medicine without asking your doctor or pharmacist.
      </p>
    </section>
  );
}

export default function Assistant() {
  const { role } = useUser();
  const { busy, error, run } = useAction();
  const [entries, setEntries] = useState<Entry[]>([]);
  const [text, setText] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [language, setLanguage] = useState("English");
  const fileInput = useRef<HTMLInputElement>(null);
  const end = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (entries.length > 0) end.current?.scrollIntoView({ block: "nearest" });
  }, [entries, busy]);

  const removeFile = () => {
    setFile(null);
    if (fileInput.current) fileInput.current.value = "";
  };

  const send = (message: string) =>
    run(async () => {
      if (file && file.size > MAX_FILE_BYTES) {
        throw new Error("This file is too large. Upload one of 8 MB or less.");
      }
      const asked: Entry[] = [...entries, { from: "person", text: message, fileName: file?.name }];
      setEntries(asked);
      setText("");
      try {
        const answer: Entry = file
          ? { from: "document", analysis: await api.readDocument(file, message, language) }
          : { from: "assistant", ...(await api.chat(historyOf(asked))) };
        setEntries([...asked, answer]);
        removeFile();
      } catch (e) {
        // Put the message back, so it can be sent again.
        setEntries(entries);
        setText(message);
        throw e;
      }
    });

  const canSend = !busy && (file !== null || text.trim() !== "");

  return (
    <div className="assistant directory">
      <div className="page-head">
        <h1>Assistant</h1>
        {entries.length > 0 && (
          <button className="button" disabled={busy} onClick={() => setEntries([])}>
            Clear chat
          </button>
        )}
      </div>

      <div className="chat" aria-live="polite">
        {entries.length === 0 && (
          <div className="chat-start">
            <Logo />
            <h2>What do you need help with?</h2>
            <p>
              Ask about doctors and appointments, or attach a report or prescription to have it explained.
            </p>
            <ul>
              <li>
                <button
                  className="chat-idea chat-attach"
                  disabled={busy}
                  onClick={() => fileInput.current?.click()}
                >
                  <FileText aria-hidden />
                  <span>
                    <strong>Explain a report or prescription</strong>
                    PDF or photo, up to 8 MB
                  </span>
                </button>
              </li>
              {examples[role].map((example) => (
                <li key={example}>
                  <button className="chat-idea" disabled={busy} onClick={() => send(example)}>
                    <span>{example}</span>
                    <ArrowUpRight aria-hidden />
                  </button>
                </li>
              ))}
            </ul>
          </div>
        )}
        {entries.map((entry, i) =>
          entry.from === "person" ? (
            <div className="said" key={i}>
              {entry.fileName && (
                <p className="said-file">
                  <Paperclip aria-hidden /> {entry.fileName}
                </p>
              )}
              {entry.text && <p>{entry.text}</p>}
            </div>
          ) : (
            <div className="answer reply" key={i}>
              <Logo />
              {entry.from === "document" ? (
                <AnalysisCard analysis={entry.analysis} />
              ) : (
                <>
                  {entry.text && <p className="bubble">{entry.text}</p>}
                  {entry.proposals.map((proposal, j) => (
                    <ProposalCard key={j} proposal={proposal} />
                  ))}
                </>
              )}
            </div>
          ),
        )}
        {busy && (
          <div className="answer reply">
            <Logo />
            <p className="bubble thinking">{file ? "Reading the document…" : "Thinking…"}</p>
          </div>
        )}
        <div ref={end} />
      </div>

      <form
        className="composer"
        onSubmit={(e) => {
          e.preventDefault();
          if (canSend) void send(text.trim());
        }}
      >
        {/* Here rather than in the chat, so it is always in view */}
        <ErrorNote>{error}</ErrorNote>
        {file && (
          <div className="composer-file">
            <Paperclip aria-hidden />
            <span>{file.name}</span>
            <select
              aria-label="Explain in"
              value={language}
              onChange={(e) => setLanguage(e.target.value)}
            >
              <option>English</option>
              <option>Hindi</option>
            </select>
            <button type="button" className="icon-button" aria-label="Remove file" onClick={removeFile}>
              <X aria-hidden />
            </button>
          </div>
        )}
        <div className="composer-row">
          <input
            ref={fileInput}
            type="file"
            hidden
            accept="application/pdf,image/jpeg,image/png"
            onChange={(e) => setFile(e.target.files?.[0] ?? null)}
          />
          <button
            type="button"
            className="icon-button"
            aria-label="Attach a report or prescription"
            title="Attach a report or prescription"
            disabled={busy}
            onClick={() => fileInput.current?.click()}
          >
            <Paperclip aria-hidden />
          </button>
          <textarea
            aria-label="Message"
            placeholder={file ? "Add a question (optional)" : "Ask a question"}
            rows={1}
            maxLength={file ? 500 : 4000}
            value={text}
            onChange={(e) => setText(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
                e.preventDefault();
                e.currentTarget.form?.requestSubmit();
              }
            }}
          />
          <button className="button primary" disabled={!canSend}>
            Send
          </button>
        </div>
        <p className="hint">
          Messages and files are sent to the hospital's AI provider. In an emergency, call 112.
        </p>
      </form>
    </div>
  );
}
