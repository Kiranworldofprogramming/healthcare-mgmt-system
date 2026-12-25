import { useCallback, useState } from "react";
import { Link } from "react-router";
import { api, appointmentsFor } from "../api";
import AppointmentBook from "../AppointmentBook";
import { useAuth, useUser } from "../auth";
import { isPast } from "../format";
import { useAction, useLoad } from "../hooks";
import type { Appointment, Doctor } from "../types";
import { ErrorNote, Loaded, useToast } from "../ui";

function AvailabilitySwitch({ doctor }: { doctor: Doctor }) {
  const { user, setUser } = useAuth();
  const toast = useToast();
  const { busy, error, run } = useAction();
  const available = doctor.status === "AVAILABLE";

  const toggle = () =>
    run(async () => {
      const { id, ...details } = doctor;
      const updated = await api.updateDoctor(id, {
        ...details,
        status: available ? "NOT_AVAILABLE" : "AVAILABLE",
      });
      if (user?.role === "ROLE_DOCTOR") setUser({ ...user, profile: updated });
      toast(available ? "Patients can no longer book you" : "Patients can book you again");
    });

  return (
    <div>
      <label className="switch">
        <input
          type="checkbox"
          role="switch"
          checked={available}
          disabled={busy}
          onChange={toggle}
        />
        Taking new appointments
      </label>
      <ErrorNote>{error}</ErrorNote>
    </div>
  );
}

type View = "upcoming" | "waiting" | "past";

const views: { id: View; label: string; empty: string; match: (a: Appointment) => boolean }[] = [
  {
    id: "upcoming",
    label: "Upcoming",
    empty: "No upcoming appointments.",
    match: (a) => !isPast(a) && a.status !== "REJECTED",
  },
  {
    id: "waiting",
    label: "Waiting for reply",
    empty: "Nothing is waiting for a reply.",
    match: (a) => a.status === "PENDING",
  },
  {
    id: "past",
    label: "History",
    empty: "No past or cancelled appointments.",
    match: (a) => isPast(a) || a.status === "REJECTED",
  },
];

export default function Appointments() {
  const user = useUser();
  const [view, setView] = useState<View>("upcoming");
  const { role } = user;
  const profileId = user.profile?.id;
  // Reload only for a different person, not when the profile's details change.
  const loader = useCallback(() => appointmentsFor(user), [role, profileId]);
  const state = useLoad(loader);
  const current = views.find((v) => v.id === view)!;

  return (
    <>
      <div className="page-head">
        <h1>{role === "ROLE_ADMIN" ? "Appointments" : "Your appointments"}</h1>
        {role === "ROLE_PATIENT" && (
          <Link className="button primary" to="/book">
            Book an appointment
          </Link>
        )}
        {role === "ROLE_DOCTOR" && <AvailabilitySwitch doctor={user.profile} />}
      </div>
      <Loaded {...state}>
        {(all) => {
          const shown = all.filter(current.match);
          // Soonest first for what is ahead, most recent first for what has happened.
          if (view === "past") shown.reverse();
          return (
            <>
              <div className="filters" role="group" aria-label="Show">
                {views.map((v) => (
                  <button key={v.id} aria-pressed={v.id === view} onClick={() => setView(v.id)}>
                    {v.label} <span className="count">{all.filter(v.match).length}</span>
                  </button>
                ))}
              </div>
              {shown.length > 0 ? (
                <AppointmentBook appointments={shown} user={user} onChanged={state.reload} />
              ) : (
                <p className="empty">
                  {current.empty}{" "}
                  {role === "ROLE_PATIENT" && view === "upcoming" && (
                    <Link to="/book">Book an appointment</Link>
                  )}
                </p>
              )}
            </>
          );
        }}
      </Loaded>
    </>
  );
}
