import { useState } from "react";
import { ClipboardList } from "lucide-react";
import { api, type SaleLine } from "../api";
import { useUser } from "../auth";
import { dateAndTime, money, plural } from "../format";
import { useAction, useLoad } from "../hooks";
import { matches } from "../pages/People";
import { Details, PopCard } from "../PopCard";
import type { Medicine, Prescription, Sale } from "../types";
import { ConfirmDialog, Dialog, ErrorNote, Field, Loaded, useToast } from "../ui";
import { costOf, isEquivalent, nameOf, packPrice, unitsOf } from "./pricing";

const DAYS_IN_QUEUE = 30;
const loadAll = async () => {
  const [prescriptions, medicines] = await Promise.all([api.prescriptions(), api.medicines()]);
  return { prescriptions, medicines };
};

const leftOf = (item: Prescription["items"][number]) => item.quantity - item.supplied;
const hasMedicinesLeft = (p: Prescription) => !p.cancelled && p.items.some((i) => leftOf(i) > 0);
const isRecent = (p: Prescription) =>
  Date.now() - new Date(p.createdAt).getTime() < DAYS_IN_QUEUE * 24 * 60 * 60 * 1000;

/** The front desk chooses what to give for each line, which sets it aside and bills it. */
function PrepareDialog({
  prescription,
  medicines,
  onSaved,
  onClose,
}: {
  prescription: Prescription;
  medicines: Medicine[];
  onSaved: (sale: Sale) => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  const [lines, setLines] = useState(() =>
    prescription.items.flatMap((item, index) => {
      if (leftOf(item) <= 0) return [];
      const prescribed = medicines.find((m) => m.id === item.medicineId);
      const options = medicines.filter(
        (m) =>
          m.active &&
          (m === prescribed ||
            (item.substituteAllowed && prescribed && isEquivalent(m, prescribed) && m.available > 0)),
      );
      const given = options.find((m) => m === prescribed && m.available > 0) ?? options[0];
      return [
        {
          item,
          index,
          options,
          medicineId: given?.id ?? "",
          quantity: String(Math.min(leftOf(item), given?.available ?? 0)),
        },
      ];
    }),
  );
  const chosen = lines
    .map((line) => ({
      ...line,
      medicine: line.options.find((m) => m.id === line.medicineId),
      count: Number(line.quantity),
    }))
    .filter((line) => line.medicine && line.count > 0);
  const total = chosen.reduce((sum, line) => sum + (costOf(line.medicine, line.count) ?? 0), 0);

  return (
    <Dialog title={`Prepare medicines for ${prescription.patientName}`} onClose={onClose}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          void run(async () => {
            if (chosen.length === 0) throw new Error("Choose at least one medicine to give.");
            const sold: SaleLine[] = chosen.map((line) => ({
              medicineId: line.medicineId,
              quantity: line.count,
              item: line.index,
            }));
            onSaved(await api.sell({ prescriptionId: prescription.id }, sold));
          });
        }}
      >
        {lines.map((line) => {
          const medicine = line.options.find((m) => m.id === line.medicineId);
          const update = (changes: Partial<typeof line>) =>
            setLines((all) => all.map((l) => (l.index === line.index ? { ...l, ...changes } : l)));
          return (
            <fieldset className="line" key={line.index}>
              <legend>
                {line.item.medicine}, {leftOf(line.item)} to give
              </legend>
              <p>
                {line.item.directions}, {plural(line.item.days, "day")}
              </p>
              {medicine ? (
                <div className="line-medicine">
                  <div className="field">
                    <label htmlFor={`give-${line.index}`}>Give</label>
                    <select
                      id={`give-${line.index}`}
                      value={line.medicineId}
                      onChange={(e) => {
                        const next = line.options.find((m) => m.id === e.target.value);
                        update({
                          medicineId: e.target.value,
                          quantity: String(Math.min(leftOf(line.item), next?.available ?? 0)),
                        });
                      }}
                    >
                      {line.options.map((m) => (
                        <option key={m.id} value={m.id}>
                          {nameOf(m)},{" "}
                          {m.available > 0
                            ? `${unitsOf(m, m.available)}, ${packPrice(m)}`
                            : "out of stock"}
                        </option>
                      ))}
                    </select>
                  </div>
                  <Field
                    label="Quantity"
                    type="number"
                    min={0}
                    max={Math.min(leftOf(line.item), medicine.available)}
                    value={line.quantity}
                    onChange={(e) => update({ quantity: e.target.value })}
                  />
                </div>
              ) : (
                <p className="hint">This medicine is no longer sold here.</p>
              )}
            </fieldset>
          );
        })}
        <p className="hint">
          You can give the rest later. Batches that expire first are used first, so the bill can differ a little
          from this price.
        </p>
        <ErrorNote>{error}</ErrorNote>
        <div className="actions">
          <button className="button primary" disabled={busy}>
            Set aside and bill, about {money(total)}
          </button>
        </div>
      </form>
    </Dialog>
  );
}

function PrintDialog({ prescription: p, onClose }: { prescription: Prescription; onClose: () => void }) {
  return (
    <Dialog title="Prescription" className="receipt" onClose={onClose}>
      <p>
        <strong>{p.patientName}</strong>, {dateAndTime(p.createdAt)}. Dr. {p.doctorName}, Smart Healthcare
      </p>
      <dl className="details">
        {p.items.map((item) => (
          <div key={item.medicineId}>
            <dt>
              {item.medicine} ({item.genericName})
            </dt>
            <dd>
              {item.directions}, {plural(item.days, "day")}. Quantity {item.quantity}
            </dd>
          </div>
        ))}
        {p.advice && (
          <div>
            <dt>Advice</dt>
            <dd>{p.advice}</dd>
          </div>
        )}
      </dl>
      <p className="hint">Other pharmacies may ask for a copy that the doctor has signed.</p>
      <div className="actions">
        <button className="button primary" onClick={() => window.print()}>
          Print prescription
        </button>
      </div>
    </Dialog>
  );
}

type Open = { kind: "prepare" | "print" | "cancel"; prescription: Prescription } | null;

export default function Prescriptions({ onPrepared }: { onPrepared: () => void }) {
  const { role } = useUser();
  const toast = useToast();
  const state = useLoad(loadAll);
  const [showAll, setShowAll] = useState(role !== "ROLE_ADMIN");
  const [open, setOpen] = useState<Open>(null);
  const [search, setSearch] = useState("");
  const close = () => setOpen(null);

  return (
    <>
      {role !== "ROLE_PATIENT" && (
        <div className="pharmacy-tools">
          <input
            className="search"
            type="search"
            placeholder="Search by patient or medicine"
            aria-label="Search by patient or medicine"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          {role === "ROLE_ADMIN" && (
            <select
              aria-label="Show"
              value={showAll ? "all" : "waiting"}
              onChange={(e) => setShowAll(e.target.value === "all")}
            >
              <option value="waiting">To prepare, last {DAYS_IN_QUEUE} days</option>
              <option value="all">All prescriptions</option>
            </select>
          )}
        </div>
      )}
      <Loaded {...state}>
        {({ prescriptions, medicines }) => {
          const listed = prescriptions.filter((p) => showAll || (hasMedicinesLeft(p) && isRecent(p)));
          const shown = listed.filter((p) =>
            matches(
              search,
              p.patientName,
              `Dr. ${p.doctorName}`,
              ...p.items.flatMap((item) => [item.medicine, item.genericName]),
            ),
          );
          const priced = new Map(medicines.map((m) => [m.id, m]));
          return (
            <>
              {listed.length > 0 && shown.length === 0 && (
                <p className="empty">No prescription matches.</p>
              )}
              {listed.length === 0 && (
                <p className="empty">
                  {showAll ? "No prescriptions yet." : "No medicines are waiting to be prepared."}
                  {role === "ROLE_DOCTOR" &&
                    " To write one, choose Prescribe on a confirmed or completed appointment."}
                </p>
              )}
              <ul className="slips">
                {shown.map((p) => (
                  <PopCard
                    key={p.id}
                    className="card"
                    name={role === "ROLE_PATIENT" ? `Dr. ${p.doctorName}` : p.patientName}
                    more={
                      <Details
                        rows={[
                          ["Patient", p.patientName],
                          ["Prescribed by", `Dr. ${p.doctorName}`],
                          [
                            "Other brands",
                            p.items.every((item) => item.substituteAllowed)
                              ? "Allowed for every medicine"
                              : p.items.some((item) => item.substituteAllowed)
                                ? `Not allowed for ${p.items
                                    .filter((item) => !item.substituteAllowed)
                                    .map((item) => item.medicine)
                                    .join(", ")}`
                                : "Not allowed",
                          ],
                        ]}
                      />
                    }
                  >
                    {(title) => (
                      <>
                        <div className="card-head">
                          <span className="avatar">
                            <ClipboardList aria-hidden />
                          </span>
                          <div>
                            <h2>{title}</h2>
                            <p>
                              {role === "ROLE_ADMIN" && `Dr. ${p.doctorName}, `}
                              {dateAndTime(p.createdAt)}
                            </p>
                          </div>
                          {p.cancelled && <span className="status">Cancelled</span>}
                        </div>
                        <ul className="slip-items">
                          {p.items.map((item) => {
                            const cost = costOf(priced.get(item.medicineId), leftOf(item));
                            return (
                              <li key={item.medicineId}>
                                <p>
                                  <strong>{item.medicine}</strong> ({item.genericName})
                                </p>
                                <p>
                                  {item.directions}, {plural(item.days, "day")}
                                </p>
                                <span className="slip-value">
                                  {item.supplied > 0
                                    ? `${item.supplied} of ${item.quantity} prepared`
                                    : `Quantity ${item.quantity}`}
                                </span>
                                {!p.cancelled && leftOf(item) > 0 && (
                                  <p className="hint">
                                    {cost === null
                                      ? "Not enough in stock here"
                                      : `In stock, about ${money(cost)}`}
                                  </p>
                                )}
                              </li>
                            );
                          })}
                        </ul>
                        {p.advice && (
                          <p className="cheaper">
                            <strong>Advice:</strong> {p.advice}
                          </p>
                        )}
                        <div className="row-actions">
                          {role === "ROLE_ADMIN" && hasMedicinesLeft(p) && (
                            <button onClick={() => setOpen({ kind: "prepare", prescription: p })}>
                              Prepare medicines
                            </button>
                          )}
                          {!p.cancelled && (
                            <button onClick={() => setOpen({ kind: "print", prescription: p })}>Print</button>
                          )}
                          {role === "ROLE_DOCTOR" && !p.cancelled && p.items.every((i) => i.supplied === 0) && (
                            <button onClick={() => setOpen({ kind: "cancel", prescription: p })}>
                              Cancel prescription
                            </button>
                          )}
                        </div>
                      </>
                    )}
                  </PopCard>
                ))}
              </ul>
              {open?.kind === "prepare" && (
                <PrepareDialog
                  prescription={open.prescription}
                  medicines={medicines}
                  onSaved={(sale) => {
                    toast(
                      sale.billed
                        ? "Medicines set aside and billed"
                        : "Medicines set aside, but the bill failed. Create it in Orders.",
                    );
                    onPrepared();
                  }}
                  onClose={close}
                />
              )}
            </>
          );
        }}
      </Loaded>
      {open?.kind === "print" && <PrintDialog prescription={open.prescription} onClose={close} />}
      {open?.kind === "cancel" && (
        <ConfirmDialog
          title="Cancel this prescription?"
          confirmLabel="Cancel prescription"
          cancelLabel="Keep prescription"
          onClose={close}
          onConfirm={async () => {
            await api.cancelPrescription(open.prescription.id);
            close();
            toast("Prescription cancelled");
            state.reload();
          }}
        >
          The pharmacy can no longer give these medicines to {open.prescription.patientName}.
        </ConfirmDialog>
      )}
    </>
  );
}
