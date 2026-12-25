import type { Appointment } from "./types";

export const fullName = (person: { firstName: string; lastName: string }) =>
  `${person.firstName} ${person.lastName}`;

const pad = (n: number) => String(n).padStart(2, "0");

export const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
};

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
