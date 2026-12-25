import type { Appointment } from "./types";

export const fullName = (person: { firstName: string; lastName: string }) =>
  `${person.firstName} ${person.lastName}`;

const pad = (n: number) => String(n).padStart(2, "0");

/** The date some days from now, such as "2026-12-19". */
const dateIn = (days: number) => {
  const d = new Date();
  d.setDate(d.getDate() + days);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
};

export const today = () => dateIn(0);

/** "Today", "Tomorrow" or "Yesterday" for a date such as "2026-12-19", if it is one of them. */
export const relativeDay = (date: string) =>
  ({ [dateIn(0)]: "Today", [dateIn(1)]: "Tomorrow", [dateIn(-1)]: "Yesterday" })[date];

export const isPast = (appointment: Appointment) =>
  new Date(appointment.appointmentTime) < new Date();

const part = (options: Intl.DateTimeFormatOptions) => (time: string) =>
  new Intl.DateTimeFormat(undefined, options).format(new Date(time));

export const dayNumber = part({ day: "numeric" });
export const weekday = part({ weekday: "long" });
export const monthYear = part({ month: "long", year: "numeric" });
export const clock = part({ hour: "numeric", minute: "2-digit" });
export const dateAndTime = part({ dateStyle: "long", timeStyle: "short" });

export const plural = (count: number, noun: string) => `${count} ${noun}${count === 1 ? "" : "s"}`;

const rupees = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });
/** Paise as rupees, such as "₹1,500.00". */
export const money = (paise: number) => rupees.format(paise / 100);
