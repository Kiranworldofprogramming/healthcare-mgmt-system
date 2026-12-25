import { useId } from "react";
import type { Medicine } from "../types";
import { Field } from "../ui";
import { fullLabel } from "./medicines";

/** Finds the medicine for the text in a picker. */
export const pickMedicine = (medicines: Medicine[], text: string) =>
  medicines.find((m) => fullLabel(m).toLowerCase() === text.trim().toLowerCase());

/** A text box that suggests medicines by brand or salt while typing. */
export default function MedicinePicker({
  medicines,
  text,
  onText,
}: {
  medicines: Medicine[];
  text: string;
  onText: (text: string) => void;
}) {
  const id = useId();
  return (
    <>
      <Field
        label="Medicine"
        list={id}
        autoComplete="off"
        value={text}
        onChange={(e) => {
          onText(e.target.value);
          e.target.setCustomValidity(
            e.target.value && !pickMedicine(medicines, e.target.value)
              ? "Choose a medicine from the list."
              : "",
          );
        }}
      />
      <datalist id={id}>
        {medicines.map((m) => (
          <option key={m.id} value={fullLabel(m)}>
            {m.genericName}
          </option>
        ))}
      </datalist>
    </>
  );
}
