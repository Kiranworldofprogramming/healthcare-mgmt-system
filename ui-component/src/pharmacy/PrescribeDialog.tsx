import { useState } from "react";
import { api } from "../api";
import { formValues } from "../forms";
import { fullName, money } from "../format";
import { useAction, useLoad } from "../hooks";
import type { Appointment, Medicine } from "../types";
import { Dialog, ErrorNote, Field, Loaded, TextArea } from "../ui";
import { cheaperOption, costOf, fullLabel, nameOf, packPrice, unitsOf } from "./medicines";
import MedicinePicker, { pickMedicine } from "./MedicinePicker";

const MOST_LINES = 15;

/** What the doctor should know about a medicine before choosing it. */
function StockNote({
  medicine,
  medicines,
  quantity,
  onSwitch,
}: {
  medicine: Medicine;
  medicines: Medicine[];
  quantity: number;
  onSwitch: (medicine: Medicine) => void;
}) {
  const cheaper = cheaperOption(medicine, medicines);
  const cost = quantity > 0 ? costOf(medicine, quantity) : null;
  return (
    <p className="hint">
      {medicine.genericName}.{" "}
      {medicine.available > 0
        ? `${unitsOf(medicine, medicine.available)} in stock, ${packPrice(medicine)}.`
        : "Not in stock here. The patient can buy it elsewhere."}
      {cost !== null && ` This quantity costs about ${money(cost)}.`}
      {cheaper && (
        <>
          {" "}
          <button type="button" className="text-button" onClick={() => onSwitch(cheaper)}>
            Use {nameOf(cheaper)} instead, {packPrice(cheaper)}
          </button>
        </>
      )}
    </p>
  );
}

export default function PrescribeDialog({
  appointment,
  onSaved,
  onClose,
}: {
  appointment: Appointment;
  onSaved: () => void;
  onClose: () => void;
}) {
  const state = useLoad(api.medicines);
  const { busy, error, run } = useAction();
  const [lines, setLines] = useState([{ key: 0, text: "", quantity: "" }]);

  const change = (key: number, changes: Partial<(typeof lines)[number]>) =>
    setLines((all) => all.map((line) => (line.key === key ? { ...line, ...changes } : line)));

  return (
    <Dialog title={`Prescribe for ${fullName(appointment.patient)}`} onClose={onClose}>
      <Loaded {...state}>
        {(medicines) =>
          medicines.length === 0 ? (
            <p className="empty">The pharmacy has no medicines yet. Ask the front desk to add them.</p>
          ) : (
            <form
              onSubmit={(e) => {
                const value = formValues(e);
                void run(async () => {
                  await api.prescribe({
                    doctorId: appointment.doctor.id,
                    appointmentId: appointment.id,
                    advice: value("advice"),
                    items: lines.map((line) => {
                      const medicine = pickMedicine(medicines, line.text);
                      if (!medicine) throw new Error(`Choose "${line.text}" from the list.`);
                      return {
                        medicineId: medicine.id,
                        directions: value(`directions-${line.key}`),
                        days: Number(value(`days-${line.key}`)),
                        quantity: Number(line.quantity),
                        substituteAllowed: value(`substitute-${line.key}`) === "on",
                      };
                    }),
                  });
                  onSaved();
                });
              }}
            >
              {lines.map((line, i) => {
                const medicine = pickMedicine(medicines, line.text);
                return (
                  <fieldset className="line" key={line.key}>
                    <legend>Medicine {i + 1}</legend>
                    <MedicinePicker
                      medicines={medicines}
                      text={line.text}
                      onText={(text) => change(line.key, { text })}
                    />
                    {medicine && (
                      <StockNote
                        medicine={medicine}
                        medicines={medicines}
                        quantity={Number(line.quantity)}
                        onSwitch={(m) => change(line.key, { text: fullLabel(m) })}
                      />
                    )}
                    <Field
                      label="How to take it"
                      name={`directions-${line.key}`}
                      maxLength={200}
                      autoComplete="off"
                      hint="For example, 1 tablet twice a day after food"
                    />
                    <div className="pair">
                      <Field label="Days" name={`days-${line.key}`} type="number" min={1} max={365} />
                      <Field
                        label={medicine ? `Total ${unitsOf(medicine, 2).slice(2)}` : "Total quantity"}
                        type="number"
                        min={1}
                        max={2000}
                        value={line.quantity}
                        onChange={(e) => change(line.key, { quantity: e.target.value })}
                      />
                    </div>
                    <label className="check">
                      <input type="checkbox" name={`substitute-${line.key}`} />
                      The pharmacy may give another brand of the same medicine
                    </label>
                    {lines.length > 1 && (
                      <button
                        type="button"
                        className="text-button"
                        onClick={() => setLines((all) => all.filter((l) => l.key !== line.key))}
                      >
                        Remove medicine {i + 1}
                      </button>
                    )}
                  </fieldset>
                );
              })}
              {lines.length < MOST_LINES && (
                <div>
                  <button
                    type="button"
                    className="button"
                    onClick={() =>
                      setLines((all) => [...all, { key: all[all.length - 1].key + 1, text: "", quantity: "" }])
                    }
                  >
                    Add another medicine
                  </button>
                </div>
              )}
              <TextArea label="Advice (optional)" name="advice" maxLength={300} rows={2} required={false} />
              <ErrorNote>{error}</ErrorNote>
              <div className="actions">
                <button className="button primary" disabled={busy}>
                  Save prescription
                </button>
              </div>
            </form>
          )
        }
      </Loaded>
    </Dialog>
  );
}
