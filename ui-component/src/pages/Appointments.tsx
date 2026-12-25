import { useCallback, useState } from "react";
import { Link } from "react-router";
import { api, appointmentsFor } from "../api";
import AppointmentBook from "../AppointmentBook";
import { useAuth, useUser } from "../auth";
import { fullName, isPast } from "../format";
import { useAction, useLoad } from "../hooks";
import type { Appointment, Doctor } from "../types";
import { ErrorNote, Loaded, useToast } from "../ui";
import { matches } from "./People";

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

const searchLabels = {
  ROLE_ADMIN: "Search by patient, doctor or speciality",
  ROLE_DOCTOR: "Search by patient or reason",
  ROLE_PATIENT: "Search by doctor or reason",
};

export default function Appointments() {
  const user = useUser();
  const [view, setView] = useState<View>("upcoming");
  const [search, setSearch] = useState("");
  const { role } = user;
  const profileId = user.profile?.id;
  // Reload only for a different person, not when the profile's details change.
  const loader = useCallback(() => appointmentsFor(user), [role, profileId]);
  const state = useLoad(loader);
  const current = views.find((v) => v.id === view)!;

  return (
    <div className="directory">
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
          const found = all.filter((a) =>
            matches(
              search,
              fullName(a.patient),
              `Dr. ${fullName(a.doctor)}`,
              a.doctor.speciality,
              a.notes,
            ),
          );
          const shown = found.filter(current.match);
          // Soonest first for what is ahead, most recent first for what has happened.
          if (view === "past") shown.reverse();
          return (
            <>
              {all.length > 0 && (
                <input
                  className="search"
                  type="search"
                  placeholder={searchLabels[role]}
                  aria-label={searchLabels[role]}
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
              )}
              <div className="filters" role="group" aria-label="Show">
                {views.map((v) => (
                  <button key={v.id} aria-pressed={v.id === view} onClick={() => setView(v.id)}>
                    {v.label} <span className="count">{found.filter(v.match).length}</span>
                  </button>
                ))}
              </div>
              {shown.length > 0 ? (
                <AppointmentBook appointments={shown} user={user} onChanged={state.reload} />
              ) : search.trim() ? (
                <div className="empty">
                  <p>No appointment matches here.</p>
                  <button className="text-button" onClick={() => setSearch("")}>
                    Clear search
                  </button>
                </div>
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
    </div>
  );
}
