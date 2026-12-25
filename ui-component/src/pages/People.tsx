import { useCallback, useState, type ReactNode } from "react";
import { api } from "../api";
import AppointmentBook from "../AppointmentBook";
import { useUser } from "../auth";
import { DoctorForm, NewLoginDialog, PatientForm } from "../forms";
import { fullName, plural } from "../format";
import { useLoad } from "../hooks";
import type { Appointment, Doctor, DoctorStatus, NewLogin, Patient } from "../types";
import { ConfirmDialog, Dialog, Loaded, useToast } from "../ui";

const matches = (search: string, ...texts: string[]) =>
  texts.join(" ").toLowerCase().includes(search.trim().toLowerCase());

function HistoryDialog({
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

function PeoplePage({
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
    <>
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
    </>
  );
}

function Contact({ person }: { person: Doctor | Patient }) {
  return (
    <p className="contact">
      <a href={`mailto:${person.email}`}>{person.email}</a>
      <a href={`tel:${person.phone}`}>{person.phone}</a>
    </p>
  );
}

type Open<T> = { kind: "add" } | { kind: "edit" | "history" | "remove"; person: T } | null;
type Issued = { name: string; login: NewLogin } | null;

const doctorStatusLabels: Record<DoctorStatus, string> = {
  AVAILABLE: "Taking appointments",
  NOT_AVAILABLE: "Away",
  DISABLED: "Left the hospital",
};

export function Doctors() {
  const toast = useToast();
  const state = useLoad(api.doctors);
  const [search, setSearch] = useState("");
  const [open, setOpen] = useState<Open<Doctor>>(null);
  const [issued, setIssued] = useState<Issued>(null);
  const close = useCallback(() => setOpen(null), []);
  const changed = (message: string) => {
    close();
    toast(message);
    state.reload();
  };

  return (
    <PeoplePage
      title="Doctors"
      addLabel="Add doctor"
      onAdd={() => setOpen({ kind: "add" })}
      search={search}
      onSearch={setSearch}
      searchLabel="Search by name or speciality"
    >
      <Loaded {...state}>
        {(all) => {
          const shown = all.filter((d) => matches(search, fullName(d), d.speciality));
          return shown.length > 0 ? (
            <ul className="people">
              {shown.map((d) => (
                <li key={d.id}>
                  <div>
                    <h2>Dr. {fullName(d)}</h2>
                    <p>
                      {d.speciality}, {plural(d.yearsOfExperience, "year")} of experience
                    </p>
                  </div>
                  <Contact person={d} />
                  <span className="status" data-doctor={d.status}>
                    {doctorStatusLabels[d.status]}
                  </span>
                  <div className="row-actions">
                    <button onClick={() => setOpen({ kind: "history", person: d })}>
                      Appointments
                    </button>
                    <button onClick={() => setOpen({ kind: "edit", person: d })}>Edit</button>
                    {d.status !== "DISABLED" && (
                      <button onClick={() => setOpen({ kind: "remove", person: d })}>Remove</button>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <p className="empty">
              {all.length > 0 ? "No doctor matches your search." : "No doctors yet."}
            </p>
          );
        }}
      </Loaded>

      {open?.kind === "add" && (
        <Dialog title="Add doctor" onClose={close}>
          <DoctorForm
            submitLabel="Add doctor"
            onSave={async (input) => {
              const { person, login } = await api.addDoctor(input);
              setIssued({ name: `Dr. ${fullName(person)}`, login });
              changed("Doctor added");
            }}
          />
        </Dialog>
      )}
      {open?.kind === "edit" && (
        <Dialog title={`Edit Dr. ${fullName(open.person)}`} onClose={close}>
          <DoctorForm
            doctor={open.person}
            submitLabel="Save changes"
            onSave={async (input) => {
              await api.updateDoctor(open.person.id, input);
              changed("Changes saved");
            }}
          />
        </Dialog>
      )}
      {open?.kind === "history" && (
        <HistoryDialog
          name={`Dr. ${fullName(open.person)}`}
          load={() => api.doctorAppointments(open.person.id)}
          onClose={close}
        />
      )}
      {open?.kind === "remove" && (
        <ConfirmDialog
          title={`Remove Dr. ${fullName(open.person)}?`}
          confirmLabel="Remove doctor"
          cancelLabel="Keep doctor"
          onClose={close}
          onConfirm={async () => {
            await api.removeDoctor(open.person.id);
            changed("Doctor removed");
          }}
        >
          They can no longer use this app or be booked. Their past appointments are kept, and you can bring
          them back by editing their status.
        </ConfirmDialog>
      )}
      {issued && <NewLoginDialog {...issued} onClose={() => setIssued(null)} />}
    </PeoplePage>
  );
}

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
          const shown = all.filter((p) => matches(search, fullName(p), p.email, p.phone));
          return shown.length > 0 ? (
            <ul className="people">
              {shown.map((p) => (
                <li key={p.id}>
                  <div>
                    <h2>{fullName(p)}</h2>
                    <p>Age {p.age}</p>
                  </div>
                  <Contact person={p} />
                  <div className="row-actions">
                    <button onClick={() => setOpen({ kind: "history", person: p })}>
                      Appointments
                    </button>
                    <button onClick={() => setOpen({ kind: "edit", person: p })}>Edit</button>
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <p className="empty">
              {all.length > 0 ? "No patient matches your search." : "No patients yet."}
            </p>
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
