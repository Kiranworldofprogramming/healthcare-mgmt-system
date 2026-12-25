const pad = (n: number) => String(n).padStart(2, "0");

/** Now, in the format a datetime-local input uses. */
export function getCurrentTime() {
  const now = new Date();
  return (
    `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}` +
    `T${pad(now.getHours())}:${pad(now.getMinutes())}`
  );
}

/** The date part of an appointment time, such as "05 Jan 2027". */
export const formatDate = (dateTime: string) =>
  new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", year: "numeric" }).format(
    new Date(dateTime),
  );

/** The time part of an appointment time, such as "09:15". */
export const formatTime = (dateTime: string) => dateTime.slice(11, 16);

export const isPast = (dateTime: string) => new Date() > new Date(dateTime);

export const fullName = (person: { firstName: string; lastName: string }) =>
  `${person.firstName} ${person.lastName}`;
