import {
  BookOpenText,
  CalendarDays,
  CalendarPlus,
  FileUp,
  IndianRupee,
  LogOut,
  MessageCircleQuestion,
  Pill,
  Stethoscope,
  UserRound,
  Users,
} from "lucide-react";
import { NavLink, Outlet } from "react-router";
import { useAuth, useUser } from "./auth";
import { fullName } from "./format";
import type { User } from "./types";

const appointments = { to: "/", label: "Appointments", icon: CalendarDays };
const assistant = { to: "/assistant", label: "Assistant", icon: MessageCircleQuestion };
const guide = { to: "/guide", label: "Guide", icon: BookOpenText };
const pharmacy = { to: "/pharmacy", label: "Pharmacy", icon: Pill };
const payments = { to: "/payments", label: "Payments", icon: IndianRupee };
const links: Record<User["role"], (typeof appointments)[]> = {
  ROLE_ADMIN: [
    appointments,
    { to: "/doctors", label: "Doctors", icon: Stethoscope },
    { to: "/patients", label: "Patients", icon: Users },
    pharmacy,
    payments,
    assistant,
    guide,
    { to: "/data", label: "Load data", icon: FileUp },
  ],
  ROLE_DOCTOR: [appointments, pharmacy, assistant, guide],
  ROLE_PATIENT: [
    appointments,
    { to: "/book", label: "Book", icon: CalendarPlus },
    pharmacy,
    payments,
    assistant,
    guide,
    { to: "/profile", label: "Details", icon: UserRound },
  ],
};

function displayName(user: User) {
  if (user.role === "ROLE_DOCTOR") return `Dr. ${fullName(user.profile)}`;
  return user.profile ? fullName(user.profile) : "Front desk";
}

export default function Layout() {
  const user = useUser();
  const { setUser } = useAuth();
  return (
    <div className="shell">
      <header className="sign">
        <p className="brand">
          <img src="/icon.svg" alt="" /> Smart Healthcare
        </p>
        <nav aria-label="Main">
          {links[user.role].map(({ to, label, icon: Icon }) => (
            <NavLink key={to} to={to} end>
              <Icon aria-hidden /> {label}
            </NavLink>
          ))}
        </nav>
        <div className="account">
          <span>{displayName(user)}</span>
          <button onClick={() => setUser(null)}>
            <LogOut aria-hidden /> Sign out
          </button>
        </div>
      </header>
      <main className="page">
        <Outlet />
      </main>
    </div>
  );
}
