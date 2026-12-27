import { useCallback, useEffect, useRef } from "react";
import { Bell, LogOut, UserRound } from "lucide-react";
import { Link, useLocation } from "react-router";
import { appointmentsFor, onAppointmentsChanged } from "./api";
import { useAuth, useUser } from "./auth";
import { dateAndTime, fullName, isPast, plural } from "./format";
import { useLoad } from "./hooks";
import type { User } from "./types";
import ThemePicker from "./ThemePicker";
import { Avatar, Loaded, Logo } from "./ui";

const SHOWN = 4;

const roleLabels: Record<User["role"], string> = {
  ROLE_ADMIN: "Administrator",
  ROLE_DOCTOR: "Doctor",
  ROLE_PATIENT: "Patient",
};

function displayName(user: User) {
  if (user.role === "ROLE_DOCTOR") return `Dr. ${fullName(user.profile)}`;
  return user.profile ? fullName(user.profile) : "Front desk";
}

function greeting(user: User) {
  const hour = new Date().getHours();
  const part = hour < 12 ? "morning" : hour < 17 ? "afternoon" : "evening";
  const name =
    user.role === "ROLE_DOCTOR"
      ? `, Dr. ${user.profile.lastName}`
      : user.role === "ROLE_PATIENT"
        ? `, ${user.profile.firstName}`
        : "";
  return `Good ${part}${name}`;
}

const todayLabel = () =>
  new Intl.DateTimeFormat(undefined, { weekday: "long", day: "numeric", month: "long" }).format();

/** Staff see the requests that need a reply. Patients see their confirmed visits. */
function Alerts() {
  const user = useUser();
  const { pathname } = useLocation();
  const panel = useRef<HTMLDivElement>(null);
  const { role } = user;
  const profileId = user.profile?.id;
  // Load again only for a different person, not when the profile's details change.
  const loader = useCallback(() => appointmentsFor(user), [role, profileId]);
  const state = useLoad(loader);
  const { reload } = state;
  useEffect(() => onAppointmentsChanged(reload), [reload]);
  useEffect(() => panel.current?.hidePopover(), [pathname]);

  const isPatient = role === "ROLE_PATIENT";
  const wanted = isPatient ? "CONFIRMED" : "PENDING";
  const list = (state.data ?? [])
    .filter((a) => a.status === wanted && !isPast(a))
    .sort((a, b) => a.appointmentTime.localeCompare(b.appointmentTime));
  const title = isPatient ? "Your confirmed visits" : "Waiting for a reply";
  const count = plural(list.length, isPatient ? "confirmed visit" : "request");

  return (
    <>
      <button
        className="header-bell"
        popoverTarget="header-alerts"
        aria-label={state.data ? `${title}: ${count}` : title}
        title={title}
      >
        <Bell aria-hidden />
        {list.length > 0 && <span aria-hidden>{list.length > 99 ? "99+" : list.length}</span>}
      </button>
      <div
        ref={panel}
        id="header-alerts"
        className="header-panel"
        popover="auto"
        onToggle={(e) => e.newState === "open" && reload()}
      >
        <h2>{title}</h2>
        <Loaded {...state}>
          {() =>
            list.length === 0 ? (
              <p className="header-none">
                {isPatient ? "No confirmed visits coming up." : "Every request has a reply."}
              </p>
            ) : (
              <ul>
                {list.slice(0, SHOWN).map((a) => (
                  <li key={a.id}>
                    <Avatar person={isPatient ? a.doctor : a.patient} />
                    <div>
                      <strong>{isPatient ? `Dr. ${fullName(a.doctor)}` : fullName(a.patient)}</strong>
                      <span>{dateAndTime(a.appointmentTime)}</span>
                    </div>
                  </li>
                ))}
              </ul>
            )
          }
        </Loaded>
        <Link to="/" onClick={() => panel.current?.hidePopover()}>
          {list.length > SHOWN ? `See all ${list.length} in Appointments` : "Open Appointments"}
        </Link>
      </div>
    </>
  );
}

function AccountMenu() {
  const user = useUser();
  const { setUser } = useAuth();
  const menu = useRef<HTMLDivElement>(null);
  const picture = user.profile ? (
    <Avatar person={user.profile} />
  ) : (
    <span className="avatar">
      <UserRound aria-hidden />
    </span>
  );
  return (
    <>
      <button
        className="header-account"
        popoverTarget="header-menu"
        aria-label={`Account: ${displayName(user)}`}
      >
        {picture}
        <span>
          <strong>{displayName(user)}</strong>
          <small>{roleLabels[user.role]}</small>
        </span>
      </button>
      <div ref={menu} id="header-menu" className="header-panel header-menu" popover="auto">
        <div className="header-who">
          <strong>{displayName(user)}</strong>
          <span>{user.email}</span>
        </div>
        {user.role === "ROLE_PATIENT" && (
          <Link to="/profile" onClick={() => menu.current?.hidePopover()}>
            <UserRound aria-hidden /> Your details
          </Link>
        )}
        <button onClick={() => setUser(null)}>
          <LogOut aria-hidden /> Sign out
        </button>
      </div>
    </>
  );
}

export default function Header() {
  const user = useUser();
  return (
    <header className="header">
      <Link className="brand" to="/">
        <Logo /> Smart Healthcare
      </Link>
      <div className="header-greeting">
        <strong>{greeting(user)}</strong>
        <span>{todayLabel()}</span>
      </div>
      <div className="header-tools">
        <ThemePicker />
        <Alerts />
        <AccountMenu />
      </div>
    </header>
  );
}
