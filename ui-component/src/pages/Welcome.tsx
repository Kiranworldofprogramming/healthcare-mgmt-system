import type { ReactNode } from "react";
import { Link } from "react-router";
import { api } from "../api";
import { useAuth } from "../auth";
import Corridor from "../Corridor";
import { formValues } from "../forms";
import { useAction } from "../hooks";
import { ErrorNote, Field } from "../ui";

type Sign = { title: string; text: string }[];

const whoSignsIn: Sign = [
  { title: "Patients", text: "Book a visit and read your doctor's notes" },
  { title: "Doctors", text: "Reply to requests and complete visits" },
  { title: "Front desk", text: "Manage doctors, patients and bookings" },
];

const whatPatientsGet: Sign = [
  { title: "Appointments", text: "Book a doctor and read their notes" },
  { title: "Pharmacy", text: "See your prescriptions and what they cost" },
  { title: "Payments", text: "Pay your bills and keep the receipts" },
];

function Welcome({ sign, children }: { sign: Sign; children: ReactNode }) {
  return (
    <div className="welcome">
      <aside className="lobby">
        <dl>
          {sign.map(({ title, text }) => (
            <div key={title}>
              <dt>{title}</dt>
              <dd>{text}</dd>
            </div>
          ))}
        </dl>
        <Corridor />
      </aside>
      <div className="welcome-side">
        <Link className="brand" to="/">
          <img src="/icon.svg" alt="" /> Smart Healthcare
        </Link>
        <main>{children}</main>
      </div>
    </div>
  );
}

export function Login() {
  const { signIn } = useAuth();
  const { busy, error, run } = useAction();
  return (
    <Welcome sign={whoSignsIn}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const data = new FormData(e.currentTarget);
          void run(() =>
            signIn(String(data.get("username")).trim(), String(data.get("password"))),
          );
        }}
      >
        <h1>Sign in</h1>
        <Field label="Username" name="username" autoComplete="username" />
        <Field
          label="Password"
          name="password"
          type="password"
          autoComplete="current-password"
        />
        <ErrorNote>{error}</ErrorNote>
        <button className="button primary wide" disabled={busy}>
          Sign in
        </button>
        <p>
          New patient? <Link to="/register">Create an account</Link>
        </p>
      </form>
    </Welcome>
  );
}

export function Register() {
  const { signIn } = useAuth();
  const { busy, error, run } = useAction();
  return (
    <Welcome sign={whatPatientsGet}>
      <form
        onSubmit={(e) => {
          const value = formValues(e);
          void run(async () => {
            const username = value("username");
            const password = value("password");
            await api.registerPatient(
              {
                firstName: value("firstName"),
                lastName: value("lastName"),
                email: value("email"),
                phone: value("phone"),
                age: Number(value("age")),
              },
              username,
              password,
            );
            await signIn(username, password);
          });
        }}
      >
        <h1>Create a patient account</h1>
        <div className="pair">
          <Field label="First name" name="firstName" maxLength={15} autoComplete="given-name" />
          <Field label="Last name" name="lastName" maxLength={15} autoComplete="family-name" />
        </div>
        <Field label="Email" name="email" type="email" maxLength={50} autoComplete="email" />
        <div className="pair">
          <Field label="Phone" name="phone" type="tel" maxLength={30} autoComplete="tel" />
          <Field label="Age" name="age" type="number" min={0} max={100} />
        </div>
        <Field
          label="Username"
          name="username"
          minLength={3}
          maxLength={20}
          autoComplete="username"
        />
        <Field
          label="Password"
          name="password"
          type="password"
          minLength={6}
          maxLength={40}
          autoComplete="new-password"
          hint="At least 6 characters, with an uppercase letter, a number and one of @ $ ! % * ? & #"
        />
        <ErrorNote>{error}</ErrorNote>
        <button className="button primary wide" disabled={busy}>
          Create account
        </button>
        <p>
          Already registered? <Link to="/login">Sign in</Link>
        </p>
      </form>
    </Welcome>
  );
}
