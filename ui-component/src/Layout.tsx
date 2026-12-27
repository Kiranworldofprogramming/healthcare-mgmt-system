import { useEffect, useRef } from "react";
import {
  BookOpenText,
  CalendarDays,
  CalendarPlus,
  Ellipsis,
  FileUp,
  IndianRupee,
  MessageCircleQuestion,
  Pill,
  Stethoscope,
  UserRound,
  Users,
} from "lucide-react";
import { NavLink, Outlet, useLocation } from "react-router";
import { useUser } from "./auth";
import Footer from "./Footer";
import Header from "./Header";
import type { User } from "./types";

const appointments = { to: "/", label: "Appointments", icon: CalendarDays };
const assistant = { to: "/assistant", label: "Assistant", icon: MessageCircleQuestion };
const guide = { to: "/guide", label: "Guide", icon: BookOpenText };
const pharmacy = { to: "/pharmacy", label: "Pharmacy", icon: Pill };
const payments = { to: "/payments", label: "Payments", icon: IndianRupee };
type Group = { title: string; links: (typeof appointments)[] };
const groups: Record<User["role"], Group[]> = {
  ROLE_ADMIN: [
    {
      title: "Front desk",
      links: [
        appointments,
        { to: "/doctors", label: "Doctors", icon: Stethoscope },
        { to: "/patients", label: "Patients", icon: Users },
        pharmacy,
        payments,
      ],
    },
    {
      title: "Tools",
      links: [assistant, guide, { to: "/data", label: "Load data", icon: FileUp }],
    },
  ],
  ROLE_DOCTOR: [
    { title: "Your work", links: [appointments, pharmacy] },
    { title: "Help", links: [assistant, guide] },
  ],
  ROLE_PATIENT: [
    {
      title: "Your care",
      links: [appointments, { to: "/book", label: "Book", icon: CalendarPlus }, pharmacy, payments],
    },
    { title: "Help", links: [assistant, guide] },
    { title: "Account", links: [{ to: "/profile", label: "Details", icon: UserRound }] },
  ],
};

const footerLinks = [
  { to: "/", label: "Appointments" },
  { to: "/assistant", label: "Ask the assistant" },
  { to: "/guide", label: "Hospital guide" },
];

// Phones have room for five buttons. With more links than that, the fifth one opens the rest.
const ROOM = 5;

export default function Layout() {
  const { role } = useUser();
  const { pathname } = useLocation();
  const menu = useRef<HTMLElement>(null);
  useEffect(() => menu.current?.hidePopover(), [pathname]);

  const all = groups[role].flatMap((g) => g.links);
  const rest = all.length > ROOM ? all.slice(ROOM - 1) : [];
  return (
    <div className="shell">
      <Header />
      <nav className="sign" aria-label="Main">
        {groups[role].map(({ title, links }) => (
          <div key={title} className="sign-group" role="group" aria-label={title}>
            <p aria-hidden>{title}</p>
            {links.map((link) => {
              const { to, label, icon: Icon } = link;
              return (
                <NavLink key={to} to={to} end className={rest.includes(link) ? "in-more" : ""}>
                  <Icon aria-hidden /> {label}
                </NavLink>
              );
            })}
          </div>
        ))}
        {rest.length > 0 && (
          <button
            className={rest.some(({ to }) => to === pathname) ? "active" : ""}
            popoverTarget="more-menu"
          >
            <Ellipsis aria-hidden /> More
          </button>
        )}
      </nav>
      {rest.length > 0 && (
        <nav
          ref={menu}
          id="more-menu"
          className="header-panel header-menu more-menu"
          popover="auto"
          aria-label="More"
        >
          {rest.map(({ to, label, icon: Icon }) => (
            <NavLink key={to} to={to} end onClick={() => menu.current?.hidePopover()}>
              <Icon aria-hidden /> {label}
            </NavLink>
          ))}
        </nav>
      )}
      <main className="page">
        <Outlet />
      </main>
      <Footer links={footerLinks} />
    </div>
  );
}
