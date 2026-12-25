import { money, plural } from "../format";
import type { Medicine, MedicineForm } from "../types";

/** Each form with the name of one unit of it, which is what stock and prescriptions count. */
export const forms: Record<MedicineForm, { label: string; unit: string }> = {
  TABLET: { label: "Tablet", unit: "tablet" },
  CAPSULE: { label: "Capsule", unit: "capsule" },
  SYRUP: { label: "Syrup", unit: "bottle" },
  INJECTION: { label: "Injection", unit: "vial" },
  CREAM: { label: "Cream or ointment", unit: "tube" },
  DROPS: { label: "Drops", unit: "bottle" },
  INHALER: { label: "Inhaler", unit: "inhaler" },
  OTHER: { label: "Other", unit: "unit" },
};

export const unitsOf = (medicine: Medicine, count: number) =>
  plural(count, forms[medicine.form].unit);

/** The name and strength, as the pharmacy service writes them on prescriptions and orders. */
export const nameOf = (medicine: Medicine) => `${medicine.name} ${medicine.strength}`;

/** Tells apart medicines that share a name, such as tablets and syrup. */
export const fullLabel = (medicine: Medicine) =>
  `${nameOf(medicine)}, ${forms[medicine.form].label.toLowerCase()}, pack of ${medicine.packSize}`;

/** The price of some units in paise, or null without enough stock. Other batches can cost a little more or less. */
export const costOf = (medicine: Medicine | undefined, quantity: number) =>
  !medicine || medicine.mrp === null || medicine.available < quantity
    ? null
    : Math.floor((medicine.mrp * quantity) / medicine.packSize);

export const packPrice = (medicine: Medicine) =>
  medicine.mrp === null ? null : `${money(medicine.mrp)} for ${unitsOf(medicine, medicine.packSize)}`;

const unitPrice = (medicine: Medicine) => (medicine.mrp ?? Infinity) / medicine.packSize;
const plain = (text: string) => text.toLowerCase().replace(/\s+/g, "");

/** The same salt, strength and form. The service checks this again. */
export const isEquivalent = (a: Medicine, b: Medicine) =>
  a.form === b.form &&
  plain(a.genericName) === plain(b.genericName) &&
  plain(a.strength) === plain(b.strength);

/** The cheapest equivalent in stock, if it costs less than this one. */
export function cheaperOption(medicine: Medicine, all: Medicine[]) {
  const [cheapest] = all
    .filter((m) => m.active && m.available > 0 && isEquivalent(m, medicine))
    .sort((a, b) => unitPrice(a) - unitPrice(b));
  return cheapest && unitPrice(cheapest) < unitPrice(medicine) ? cheapest : null;
}

/** A month such as "2026-12", counting on from this one. */
export function monthFromNow(months: number) {
  const now = new Date();
  const date = new Date(now.getFullYear(), now.getMonth() + months, 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`;
}

/** "2027-06" as "06/2027", the way it is printed on packs. */
export const expiryLabel = (expiry: string) => expiry.split("-").reverse().join("/");
