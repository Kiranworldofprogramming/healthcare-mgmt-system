import { useEffect, useRef, useState } from "react";
import { FileText, MessageCircle, Send, X } from "lucide-react";
import { Link } from "react-router";
import { api, ApiError } from "../api";
import type { GuideAnswer } from "../types";
import { Logo } from "../ui";
import { answer, guideBusy, guideDown, suggestions, type Reply } from "./answers";

type Message =
  | { from: "person"; text: string }
  | ({ from: "bot"; sources?: GuideAnswer["sources"] } & Reply);

const welcome: Message = {
  from: "bot",
  text: "Hello. What would you like to know about the hospital or this website?",
};

export default function ChatBot() {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState<Message[]>([welcome]);
  const [text, setText] = useState("");
  const [searching, setSearching] = useState(false);
  const list = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLInputElement>(null);
  const opener = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (open) input.current?.focus();
  }, [open]);
  useEffect(() => {
    list.current?.scrollTo({ top: list.current.scrollHeight });
  }, [messages, open, searching]);

  const close = () => {
    setOpen(false);
    opener.current?.focus();
  };
  const ask = async (question: string) => {
    if (searching) return;
    const add = (message: Message) => setMessages((all) => [...all, message]);
    add({ from: "person", text: question });
    setText("");
    input.current?.focus();

    const prepared = answer(question);
    if (prepared) return add({ from: "bot", ...prepared });
    setSearching(true);
    try {
      const { text, sources } = await api.askGuideAsVisitor(question);
      add({ from: "bot", text, sources });
    } catch (e) {
      add({ from: "bot", ...(e instanceof ApiError && e.status === 429 ? guideBusy : guideDown) });
    } finally {
      setSearching(false);
    }
  };

  return (
    <div className="bot" onKeyDown={(e) => e.key === "Escape" && open && close()}>
      {open && (
        <section id="bot-panel" className="bot-panel" role="dialog" aria-label="Hospital help">
          <header>
            <Logo />
            <div>
              <h2>Hospital help</h2>
              <p>Some answers are written by AI</p>
            </div>
            <button type="button" className="icon-button" aria-label="Close" onClick={close}>
              <X aria-hidden />
            </button>
          </header>
          <div ref={list} className="bot-messages" role="log" aria-label="Messages" tabIndex={0}>
            {messages.map((m, i) =>
              m.from === "person" ? (
                <p key={i} className="said">
                  {m.text}
                </p>
              ) : (
                <div key={i} className="bubble">
                  <p>{m.text}</p>
                  {m.sources && m.sources.length > 0 && (
                    <div className="guide-sources">
                      <h3>AI answer from</h3>
                      <ul>
                        {m.sources.map((s) => (
                          <li key={`${s.title} ${s.page}`}>
                            <FileText aria-hidden /> {s.title}, page {s.page}
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                  {m.link &&
                    (m.link.to.startsWith("/") ? (
                      <Link to={m.link.to}>{m.link.label}</Link>
                    ) : (
                      <a href={m.link.to}>{m.link.label}</a>
                    ))}
                </div>
              ),
            )}
            {searching && <p className="bubble thinking">Searching the hospital's documents…</p>}
            {messages.length === 1 && (
              <div className="bot-suggestions">
                {suggestions.map((s) => (
                  <button key={s} type="button" onClick={() => void ask(s)}>
                    {s}
                  </button>
                ))}
              </div>
            )}
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (text.trim()) void ask(text.trim());
            }}
          >
            <input
              ref={input}
              aria-label="Your question"
              placeholder="Ask a question"
              autoComplete="off"
              maxLength={300}
              value={text}
              onChange={(e) => setText(e.target.value)}
            />
            <button className="button primary" aria-label="Send" disabled={searching || !text.trim()}>
              <Send aria-hidden />
            </button>
            <p className="hint">Leave out personal and health details.</p>
          </form>
        </section>
      )}
      <button
        ref={opener}
        type="button"
        className="bot-open"
        aria-expanded={open}
        aria-controls={open ? "bot-panel" : undefined}
        onClick={() => (open ? close() : setOpen(true))}
      >
        {open ? <X aria-hidden /> : <MessageCircle aria-hidden />}
        {open ? "Close" : "Need help?"}
      </button>
    </div>
  );
}
