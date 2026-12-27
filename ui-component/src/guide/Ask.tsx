import { useEffect, useRef, useState } from "react";
import { ArrowUpRight, FileText } from "lucide-react";
import { api, type GuideTurn } from "../api";
import { useAction } from "../hooks";
import type { GuideAnswer } from "../types";
import { ErrorNote, Logo } from "../ui";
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
    <div className="answer reply">
      <Logo />
      <div className="bubble guide-answer">
        <p>{answer.text}</p>
        {answer.sources.length > 0 && (
          <div className="guide-sources">
            <h3>Documents read</h3>
            <ul>
              {answer.sources.map((s) => (
                <li key={`${s.title} ${s.page}`}>
                  <FileText aria-hidden /> {s.title}, page {s.page}
                </li>
              ))}
            </ul>
          </div>
        )}
        {answer.checks.length > 0 && (
          <details>
            <summary>{answer.answered ? "How this was checked" : "Why there is no answer"}</summary>
            <Checks checks={answer.checks} />
          </details>
        )}
      </div>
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
  }, [chat, busy]);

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
            <Logo />
            <h2>What do you want to know?</h2>
            <p>Ask about the hospital. Every answer comes from its own documents.</p>
            <ul>
              {examples.map((example) => (
                <li key={example}>
                  <button className="chat-idea" onClick={() => ask(example)}>
                    <span>{example}</span>
                    <ArrowUpRight aria-hidden />
                  </button>
                </li>
              ))}
            </ul>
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
            <div className="answer reply">
              <Logo />
              <p className="bubble thinking">Searching the documents and checking the answer…</p>
            </div>
          </>
        )}
        <div ref={end} />
      </div>
      <form
        className="composer"
        onSubmit={(e) => {
          e.preventDefault();
          if (!busy && text.trim()) void ask(text.trim());
        }}
      >
        {/* Here rather than in the chat, so it is always in view */}
        <ErrorNote>{error}</ErrorNote>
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
