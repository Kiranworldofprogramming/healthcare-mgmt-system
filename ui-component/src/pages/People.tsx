import { useCallback, useState, type ReactNode } from "react";
import { Mail, Phone } from "lucide-react";
import { api } from "../api";
import AppointmentBook from "../AppointmentBook";
import { useUser } from "../auth";
import { NewLoginDialog, PatientForm } from "../forms";
import { dateAndTime, fullName, isPast, plural } from "../format";
import { useLoad } from "../hooks";
import { PopCard } from "../PopCard";
import type { Appointment, Doctor, NewLogin, Patient } from "../types";
import { Avatar, Dialog, Loaded, useToast } from "../ui";

export const matches = (search: string, ...texts: string[]) =>
  texts.join(" ").toLowerCase().includes(search.trim().toLowerCase());

export function HistoryDialog({
  name,
  load,
  onClose,
}: {
  name: string;
  load: () => Promise<Appointment[]>;
  onClose: () => void;
}) {
  const user = useUser();
  const [loader] = useState(() => load);
  const state = useLoad(loader);
  return (
    <Dialog title={`Appointments for ${name}`} onClose={onClose}>
      <Loaded {...state}>
        {(list) =>
          list.length > 0 ? (
            <AppointmentBook appointments={list.toReversed()} user={user} />
          ) : (
            <p className="empty">No appointments yet.</p>
          )
        }
      </Loaded>
    </Dialog>
  );
}

export function PeoplePage({
  title,
  addLabel,
  onAdd,
  search,
  onSearch,
  searchLabel,
  children,
}: {
  title: string;
  addLabel: string;
  onAdd: () => void;
  search: string;
  onSearch: (value: string) => void;
  searchLabel: string;
  children: ReactNode;
}) {
  return (
    <div className="directory">
      <div className="page-head">
        <h1>{title}</h1>
        <button className="button primary" onClick={onAdd}>
          {addLabel}
        </button>
      </div>
      <input
        className="search"
        type="search"
        placeholder={searchLabel}
        aria-label={searchLabel}
        value={search}
        onChange={(e) => onSearch(e.target.value)}
      />
      {children}
    </div>
  );
}

export function Contact({ person, children }: { person: Doctor | Patient; children?: ReactNode }) {
  return (
    <div className="contact">
      {children}
      <a href={`mailto:${person.email}`}>
        <Mail aria-hidden /> <span>{person.email}</span>
      </a>
      <a href={`tel:${person.phone}`}>
        <Phone aria-hidden /> <span>{person.phone}</span>
      </a>
    </div>
  );
}

const SHOWN_NEXT = 3;

/** The next few visits, loaded when a doctor's or patient's card is popped out. */
export function NextAppointments({
  load,
  withDoctor = false,
}: {
  load: () => Promise<Appointment[]>;
  withDoctor?: boolean;
}) {
  const [loader] = useState(() => load);
  const state = useLoad(loader);
  return (
    <section className="pop-more">
      <h3>Next appointments</h3>
      <Loaded {...state}>
        {(all) => {
          const next = all
            .filter((a) => !isPast(a) && (a.status === "PENDING" || a.status === "CONFIRMED"))
            .sort((a, b) => a.appointmentTime.localeCompare(b.appointmentTime));
          if (next.length === 0) return <p className="card-meta">Nothing coming up.</p>;
          return (
            <>
              <ul>
                {next.slice(0, SHOWN_NEXT).map((a) => (
                  <li key={a.id}>
                    <strong>{withDoctor ? `Dr. ${fullName(a.doctor)}` : fullName(a.patient)}</strong>
                    <span>
                      {dateAndTime(a.appointmentTime)}
                      {a.status === "PENDING" && ", waiting for reply"}
                    </span>
                  </li>
                ))}
              </ul>
              {next.length > SHOWN_NEXT && (
                <p className="card-meta">{next.length - SHOWN_NEXT} more in Appointments</p>
              )}
            </>
          );
        }}
      </Loaded>
    </section>
  );
}

export type Open<T> = { kind: "add" } | { kind: "edit" | "history" | "remove"; person: T } | null;
export type Issued = { name: string; login: NewLogin } | null;

export function Patients() {
  const toast = useToast();
  const state = useLoad(api.patients);
  const [search, setSearch] = useState("");
  const [open, setOpen] = useState<Open<Patient>>(null);
  const [issued, setIssued] = useState<Issued>(null);
  const close = useCallback(() => setOpen(null), []);
  const changed = (message: string) => {
    close();
    toast(message);
    state.reload();
  };

  return (
    <PeoplePage
      title="Patients"
      addLabel="Add patient"
      onAdd={() => setOpen({ kind: "add" })}
      search={search}
      onSearch={setSearch}
      searchLabel="Search by name, email or phone"
    >
      <Loaded {...state}>
        {(all) => {
          if (all.length === 0) return <p className="empty">No patients yet. Add the first one.</p>;
          const shown = all
            .filter((p) => matches(search, fullName(p), p.email, p.phone))
            .sort((a, b) => fullName(a).localeCompare(fullName(b)));
          if (shown.length === 0) {
            return (
              <div className="empty">
                <p>No patient matches.</p>
                <button className="text-button" onClick={() => setSearch("")}>
                  Show all patients
                </button>
              </div>
            );
          }
          return (
            <>
              <p className="directory-count" role="status">
                {search.trim()
                  ? `${shown.length} of ${plural(all.length, "patient")}`
                  : plural(all.length, "patient")}
              </p>
              <ul className="plates">
                {shown.map((p) => (
                  <PopCard
                    key={p.id}
                    className="card"
                    name={fullName(p)}
                    more={<NextAppointments load={() => api.patientAppointments(p.id)} withDoctor />}
                  >
                    {(title) => (
                      <>
                        <div className="card-head">
                          <Avatar person={p} />
                          <div>
                            <h2>{title}</h2>
                            <p>Age {p.age}</p>
                          </div>
                        </div>
                        <Contact person={p} />
                        <div className="row-actions">
                          <button onClick={() => setOpen({ kind: "history", person: p })}>
                            Appointments
                          </button>
                          <button onClick={() => setOpen({ kind: "edit", person: p })}>Edit</button>
                        </div>
                      </>
                    )}
                  </PopCard>
                ))}
              </ul>
            </>
          );
        }}
      </Loaded>

      {open?.kind === "add" && (
        <Dialog title="Add patient" onClose={close}>
          <PatientForm
            submitLabel="Add patient"
            onSave={async (input) => {
              const { person, login } = await api.addPatient(input);
              setIssued({ name: fullName(person), login });
              changed("Patient added");
            }}
          />
        </Dialog>
      )}
      {open?.kind === "edit" && (
        <Dialog title={`Edit ${fullName(open.person)}`} onClose={close}>
          <PatientForm
            patient={open.person}
            submitLabel="Save changes"
            onSave={async (input) => {
              await api.updatePatient(open.person.id, input);
              changed("Changes saved");
            }}
          />
        </Dialog>
      )}
      {open?.kind === "history" && (
        <HistoryDialog
          name={fullName(open.person)}
          load={() => api.patientAppointments(open.person.id)}
          onClose={close}
        />
      )}
      {issued && <NewLoginDialog {...issued} onClose={() => setIssued(null)} />}
    </PeoplePage>
  );
}
