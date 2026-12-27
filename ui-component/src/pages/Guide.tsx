import { useState } from "react";
import { useUser } from "../auth";
import Ask from "../guide/Ask";
import Documents from "../guide/Documents";
import Evals from "../guide/Evals";

type View = "ask" | "documents" | "evals";
const labels: Record<View, string> = { ask: "Ask", documents: "Documents", evals: "Evals" };

export default function Guide() {
  const isAdmin = useUser().role === "ROLE_ADMIN";
  const [view, setView] = useState<View>("ask");
  return (
    <div className="directory guide">
      <div className="page-head">
        <h1>Hospital guide</h1>
      </div>
      {isAdmin && (
        <div className="filters" role="group" aria-label="Show">
          {(Object.keys(labels) as View[]).map((v) => (
            <button key={v} aria-pressed={v === view} onClick={() => setView(v)}>
              {labels[v]}
            </button>
          ))}
        </div>
      )}
      {view === "ask" && <Ask />}
      {view === "documents" && <Documents />}
      {view === "evals" && <Evals />}
    </div>
  );
}
