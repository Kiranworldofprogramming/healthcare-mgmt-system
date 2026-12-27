import { useRef, useState } from "react";
import { api } from "../api";
import { plural } from "../format";
import { useAction, useLoad } from "../hooks";
import type { DataResult, SampleFormat } from "../types";
import { ErrorNote, Field, Loaded, useToast } from "../ui";

const MAX_FILE_BYTES = 2 * 1024 * 1024;
const MAX_TOTAL_BYTES = 8 * 1024 * 1024;
const ACCEPTED = ".xlsx,.xls,.csv,.tsv,.tab,.json,.jsonl,.ndjson,.yaml,.yml,.md,.markdown,.xml";
const formats: SampleFormat[] = [
  { id: "EXCEL", label: "Excel", extension: "xlsx" },
  { id: "CSV", label: "CSV", extension: "csv" },
  { id: "TSV", label: "TSV", extension: "tsv" },
  { id: "JSON", label: "JSON", extension: "json" },
  { id: "JSON_LINES", label: "JSON Lines", extension: "jsonl" },
  { id: "YAML", label: "YAML", extension: "yaml" },
  { id: "MARKDOWN", label: "Markdown", extension: "md" },
  { id: "XML", label: "XML", extension: "xml" },
];
const outcomeLabels: Record<DataResult["outcome"], string> = {
  LOADED: "Loaded",
  FAILED: "Not loaded",
  NOT_TRIED: "Not tried",
};

function summary(result: DataResult) {
  if (result.outcome === "FAILED") return "Nothing was added from this. Fix these and upload it again.";
  if (result.outcome === "NOT_TRIED") return "Something before this failed. Upload this again after fixing it.";
  const added = `${plural(result.added, "record")} added`;
  return result.skipped > 0 ? `${added}, ${result.skipped} already there` : added;
}

function Results({ results }: { results: DataResult[] }) {
  return (
    <section aria-label="Result" role="status">
      <ul className="slips">
        {results.map((r, i) => (
          <li key={i}>
            <div className="slip-head">
              <div>
                <h2>{r.fileName}</h2>
                <p>{summary(r)}</p>
              </div>
              <span className="status" data-outcome={r.outcome}>
                {outcomeLabels[r.outcome]}
              </span>
            </div>
            {r.problems.length > 0 && (
              <ul className="data-problems">
                {r.problems.map((problem, n) => (
                  <li key={n}>{problem}</li>
                ))}
              </ul>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}

/** Lets an admin load records from files. */
export default function Data() {
  const toast = useToast();
  const kinds = useLoad(api.dataFiles);
  const upload = useAction();
  const sample = useAction();
  const [files, setFiles] = useState<File[]>([]);
  const [format, setFormat] = useState(formats[0]);
  const [results, setResults] = useState<DataResult[] | null>(null);
  const form = useRef<HTMLFormElement>(null);

  return (
    <>
      <div className="page-head">
        <h1>Load data</h1>
      </div>

      <form
        ref={form}
        className="data-upload"
        onSubmit={(e) => {
          e.preventDefault();
          setResults(null);
          void upload.run(async () => {
            if (files.some((f) => f.size > MAX_FILE_BYTES)) {
              throw new Error("One of these files is too large. Each can be at most 2 MB.");
            }
            if (files.reduce((sum, f) => sum + f.size, 0) > MAX_TOTAL_BYTES) {
              throw new Error("These files are too large together. Upload at most 8 MB at a time.");
            }
            const loaded = await api.loadData(files);
            setResults(loaded);
            // Choosing a corrected file again must count as a change.
            form.current?.reset();
            setFiles([]);
            if (loaded.every((r) => r.outcome === "LOADED")) toast("Data loaded");
          });
        }}
      >
        <p>
          Add many records at once, such as sample data for a demo. Records that are already there are never
          changed. Loaded records cannot be removed together, so use a test system for made-up data.
        </p>
        <Field
          label="Files"
          type="file"
          accept={ACCEPTED}
          multiple
          onChange={(e) => setFiles([...(e.target.files ?? [])])}
          hint="Excel, CSV, TSV, JSON, JSON Lines, YAML, Markdown or XML. Choose one or more. They are recognised by their column names and loaded in the right order."
        />
        <ErrorNote>{upload.error}</ErrorNote>
        <button className="button primary" disabled={upload.busy}>
          {upload.busy ? "Loading…" : "Load files"}
        </button>
      </form>

      {results && <Results results={results} />}

      <section className="guide-section">
        <h2>What you can load</h2>
        <p>
          Every format uses the same column names. A workbook can have a sheet for each of these. JSON, YAML,
          XML and Markdown files can hold several of them too.
        </p>
        <div className="pharmacy-tools">
          <label htmlFor="sample-format">Sample format</label>
          <select
            id="sample-format"
            value={format.id}
            onChange={(e) => setFormat(formats.find((f) => f.id === e.target.value) ?? formats[0])}
          >
            {formats.map((f) => (
              <option key={f.id} value={f.id}>
                {f.label}
              </option>
            ))}
          </select>
          <button
            className="button"
            disabled={sample.busy}
            onClick={() => sample.run(() => api.downloadSamples(format))}
          >
            Download all samples
          </button>
        </div>
        <ErrorNote>{sample.error}</ErrorNote>
        <Loaded {...kinds}>
          {(all) => (
            <ol className="slips">
              {all.map((kind) => (
                <li key={kind.name}>
                  <div className="slip-head">
                    <div>
                      <h3>{kind.name}</h3>
                      <p>{kind.about}</p>
                    </div>
                    <button
                      className="button"
                      disabled={sample.busy}
                      aria-label={`Download the ${kind.name} sample`}
                      onClick={() => sample.run(() => api.downloadSample(kind.name, format))}
                    >
                      Sample
                    </button>
                  </div>
                  <details>
                    <summary>See its columns</summary>
                    <dl className="data-columns">
                      {kind.columns.map((c) => (
                        <div key={c.name} style={{ display: "contents" }}>
                          <dt>{c.name}</dt>
                          <dd>{[c.help, !c.required && "Can be blank"].filter(Boolean).join(". ")}</dd>
                        </div>
                      ))}
                    </dl>
                  </details>
                </li>
              ))}
            </ol>
          )}
        </Loaded>
      </section>
    </>
  );
}
