import { useCallback, useState } from "react";
import { BriefcaseMedical } from "lucide-react";
import { api } from "../api";
import { DoctorForm, NewLoginDialog } from "../forms";
import { fullName, plural } from "../format";
import { useAction, useLoad } from "../hooks";
import { PopCard } from "../PopCard";
import type { Doctor, DoctorStatus } from "../types";
import { Avatar, ConfirmDialog, Dialog, ErrorNote, Loaded, useToast } from "../ui";
import {
  Contact,
  HistoryDialog,
  matches,
  NextAppointments,
  PeoplePage,
  type Issued,
  type Open,
} from "./People";

const statusLabels: Record<DoctorStatus, string> = {
  AVAILABLE: "Taking appointments",
  NOT_AVAILABLE: "Away",
  DISABLED: "Left the hospital",
};
const statuses = Object.keys(statusLabels) as DoctorStatus[];

/** Each speciality once, however its capitals were typed. */
export function specialitiesOf(doctors: Doctor[]) {
  const names = new Map(doctors.map((d) => [d.speciality.trim().toLowerCase(), d.speciality.trim()]));
  return [...names].sort(([a], [b]) => a.localeCompare(b));
}

/** By name, with anyone who has left at the end. */
const inOrder = (a: Doctor, b: Doctor) =>
  Number(a.status === "DISABLED") - Number(b.status === "DISABLED") ||
  fullName(a).localeCompare(fullName(b));

function DoctorCard({
  doctor: d,
  onOpen,
  onChanged,
}: {
  doctor: Doctor;
  onOpen: (kind: "edit" | "history" | "remove") => void;
  onChanged: (message: string) => void;
}) {
  const { busy, error, run } = useAction();
  const available = d.status === "AVAILABLE";
  const name = `Dr. ${fullName(d)}`;

  const toggle = () =>
    run(async () => {
      const { id, ...details } = d;
      await api.updateDoctor(id, { ...details, status: available ? "NOT_AVAILABLE" : "AVAILABLE" });
      onChanged(available ? `${name} is now away` : `${name} is taking appointments`);
    });

  return (
    <PopCard
      className="card"
      name={name}
      more={<NextAppointments load={() => api.doctorAppointments(d.id)} />}
    >
      {(title) => (
        <>
          <div className="card-head">
            <Avatar person={d} status={d.status} />
            <div>
              <h2>{title}</h2>
              <p>{d.speciality}</p>
            </div>
          </div>
          <div className="card-status">
            <span className="status" data-doctor={d.status}>
              {statusLabels[d.status]}
            </span>
            {d.status !== "DISABLED" && (
              <button className="text-button" disabled={busy} onClick={toggle}>
                {available ? "Mark away" : "Mark as back"}
              </button>
            )}
          </div>
          <ErrorNote>{error}</ErrorNote>
          <Contact person={d}>
            <p>
              <BriefcaseMedical aria-hidden />{" "}
              <span>{plural(d.yearsOfExperience, "year")} of experience</span>
            </p>
          </Contact>
          <div className="row-actions">
            <button onClick={() => onOpen("history")}>Appointments</button>
            <button onClick={() => onOpen("edit")}>Edit</button>
            {d.status !== "DISABLED" && <button onClick={() => onOpen("remove")}>Remove</button>}
          </div>
        </>
      )}
    </PopCard>
  );
}

export default function Doctors() {
  const toast = useToast();
  const state = useLoad(api.doctors);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState<DoctorStatus | null>(null);
  const [speciality, setSpeciality] = useState("");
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
          const specialities = specialitiesOf(all);
          // An edit can remove the last doctor of the chosen speciality.
          const chosen = specialities.some(([key]) => key === speciality) ? speciality : "";
          const found = all.filter(
            (d) =>
              matches(search, fullName(d), d.speciality) &&
              (!chosen || d.speciality.trim().toLowerCase() === chosen),
          );
          const shown = found.filter((d) => !status || d.status === status).sort(inOrder);
          if (all.length === 0) return <p className="empty">No doctors yet. Add the first one.</p>;
          return (
            <>
              <div className="directory-filters">
                <div className="filters" role="group" aria-label="Show">
                  <button aria-pressed={!status} onClick={() => setStatus(null)}>
                    All <span className="count">{found.length}</span>
                  </button>
                  {statuses.map((s) => (
                    <button key={s} aria-pressed={s === status} onClick={() => setStatus(s)}>
                      {statusLabels[s]}{" "}
                      <span className="count">{found.filter((d) => d.status === s).length}</span>
                    </button>
                  ))}
                </div>
                {specialities.length > 1 && (
                  <select
                    aria-label="Speciality"
                    value={chosen}
                    onChange={(e) => setSpeciality(e.target.value)}
                  >
                    <option value="">All specialities</option>
                    {specialities.map(([key, name]) => (
                      <option key={key} value={key}>
                        {name}
                      </option>
                    ))}
                  </select>
                )}
              </div>
              {shown.length > 0 ? (
                <ul className="plates">
                  {shown.map((d) => (
                    <DoctorCard
                      key={d.id}
                      doctor={d}
                      onOpen={(kind) => setOpen({ kind, person: d })}
                      onChanged={changed}
                    />
                  ))}
                </ul>
              ) : (
                <div className="empty">
                  <p>No doctor matches.</p>
                  <button
                    className="text-button"
                    onClick={() => {
                      setSearch("");
                      setStatus(null);
                      setSpeciality("");
                    }}
                  >
                    Show all doctors
                  </button>
                </div>
              )}
            </>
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
