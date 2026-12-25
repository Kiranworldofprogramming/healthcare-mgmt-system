import { Check as Tick, X } from "lucide-react";
import type { Check } from "../types";

/** A list of evals and whether each one passed. */
export default function Checks({ checks }: { checks: Check[] }) {
  return (
    <ul className="checks">
      {checks.map((check) => (
        <li key={check.name} data-passed={check.passed}>
          {check.passed ? <Tick aria-label="Passed" /> : <X aria-label="Failed" />}
          <p>
            {check.name}
            {check.detail && <span>. {check.detail}</span>}
          </p>
        </li>
      ))}
    </ul>
  );
}
