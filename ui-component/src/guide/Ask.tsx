import { useEffect, useRef, useState } from "react";
import { api, type GuideTurn } from "../api";
import { useAction } from "../hooks";
import type { GuideAnswer } from "../types";
import { ErrorNote } from "../ui";
import Checks from "./Checks";

const HISTORY = 6;
const MAX_HISTORY_TEXT = 4000;

type Exchange = { question: string; answer: GuideAnswer };

const examples = [
  "What are the visiting hours?",
  "What should I bring when I am admitted?",
  "How do I prepare for a fasting blood test?",
];

function Answer({ answer }: { answer: GuideAnswer }) {
  return (
    <div className="answer">
      <p>{answer.text}</p>
      {answer.sources.length > 0 && (
        <p className="guide-sources">
          Documents read: {answer.sources.map((s) => `${s.title}, page ${s.page}`).join("; ")}
        </p>
      )}
      {answer.checks.length > 0 && (
        <details>
          <summary>{answer.answered ? "How this was checked" : "Why there is no answer"}</summary>
          <Checks checks={answer.checks} />
        </details>
      )}
    </div>
  );
}

export default function Ask() {
  const { busy, error, run } = useAction();
  const [chat, setChat] = useState<Exchange[]>([]);
  const [asking, setAsking] = useState("");
  const [text, setText] = useState("");
  const end = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (chat.length > 0 || busy) end.current?.scrollIntoView({ block: "nearest" });
  }, [chat, busy, error]);

  const ask = (question: string) =>
    run(async () => {
      const history = chat
        .flatMap((e): GuideTurn[] => [
          { fromPerson: true, text: e.question },
          { fromPerson: false, text: e.answer.text.slice(0, MAX_HISTORY_TEXT) },
        ])
        .slice(-HISTORY);
      setAsking(question);
      setText("");
      try {
        const answer = await api.askGuide(question, history);
        setChat((all) => [...all, { question, answer }]);
      } catch (e) {
        // Put the question back, so it can be asked again.
        setText(question);
        throw e;
      }
    });

  return (
    <div className="assistant">
      <div className="chat" aria-live="polite">
        {chat.length === 0 && !busy && (
          <div className="chat-start">
            <p>Ask about the hospital. Every answer comes from its own documents.</p>
            {examples.map((example) => (
              <button key={example} className="button" onClick={() => ask(example)}>
                {example}
              </button>
            ))}
          </div>
        )}
        {chat.map((exchange, i) => (
          <div className="answer" key={i}>
            <div className="said">{exchange.question}</div>
            <Answer answer={exchange.answer} />
          </div>
        ))}
        {busy && (
          <>
            <div className="said">{asking}</div>
            <p className="loading">Searching the documents and checking the answer…</p>
          </>
        )}
        <ErrorNote>{error}</ErrorNote>
        <div ref={end} />
      </div>
      <form
        className="composer"
        onSubmit={(e) => {
          e.preventDefault();
          if (!busy && text.trim()) void ask(text.trim());
        }}
      >
        <div className="composer-row">
          <textarea
            aria-label="Question"
            placeholder="Ask a question"
            rows={1}
            maxLength={1000}
            value={text}
            onChange={(e) => setText(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
                e.preventDefault();
                e.currentTarget.form?.requestSubmit();
              }
            }}
          />
          <button className="button primary" disabled={busy || !text.trim()}>
            Ask
          </button>
        </div>
        <p className="hint">Leave out names and phone numbers. In an emergency, call 112.</p>
      </form>
    </div>
  );
}
