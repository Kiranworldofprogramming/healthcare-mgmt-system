import { Link } from "react-router";
import { Logo } from "./ui";

/** The bottom of every page but the landing page, which has its own. */
export default function Footer({ links = [] }: { links?: { to: string; label: string }[] }) {
  return (
    <footer className="footer">
      <p className="footer-brand">
        <Logo /> © {new Date().getFullYear()} Smart Healthcare
      </p>
      {links.length > 0 && (
        <nav aria-label="Footer">
          {links.map(({ to, label }) => (
            <Link key={to} to={to}>
              {label}
            </Link>
          ))}
        </nav>
      )}
      <p>
        Emergency: <a href="tel:112">112</a>
      </p>
    </footer>
  );
}
