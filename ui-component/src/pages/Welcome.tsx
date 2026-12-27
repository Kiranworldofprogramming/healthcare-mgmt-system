import { useEffect, useId, useRef, useState, type ComponentProps, type ReactNode } from "react";
import { Eye, EyeOff } from "lucide-react";
import { Link } from "react-router";
import { api } from "../api";
import { useAuth } from "../auth";
import Corridor from "../Corridor";
import Footer from "../Footer";
import { formValues } from "../forms";
import { useAction } from "../hooks";
import ThemePicker from "../ThemePicker";
import { ErrorNote, Field, Logo } from "../ui";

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

function Welcome({
  sign,
  other,
  children,
}: {
  sign: Sign;
  /** The page the header's button leads to */
  other: { to: string; label: string };
  children: ReactNode;
}) {
  return (
    <div className="welcome">
      <header className="landing-bar">
        <Link className="brand" to="/">
          <Logo /> Smart Healthcare
        </Link>
        <div className="landing-tools">
          <ThemePicker />
          <Link className="button primary" to={other.to}>
            {other.label}
          </Link>
        </div>
      </header>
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
      <main>{children}</main>
      <Footer />
    </div>
  );
}

function PasswordField({ hint, ...input }: ComponentProps<"input"> & { hint?: string }) {
  const id = useId();
  const [shown, setShown] = useState(false);
  return (
    <div className="field">
      <label htmlFor={id}>Password</label>
      <div className="password">
        <input
          id={id}
          name="password"
          type={shown ? "text" : "password"}
          required
          aria-describedby={hint ? `${id}-hint` : undefined}
          {...input}
        />
        <button
          type="button"
          aria-label={shown ? "Hide password" : "Show password"}
          title={shown ? "Hide password" : "Show password"}
          onClick={() => setShown(!shown)}
        >
          {shown ? <EyeOff aria-hidden /> : <Eye aria-hidden />}
        </button>
      </div>
      {hint && (
        <p className="hint" id={`${id}-hint`}>
          {hint}
        </p>
      )}
    </div>
  );
}

export function Login() {
  const { signIn } = useAuth();
  const { busy, error, run } = useAction();
  return (
    <Welcome sign={whoSignsIn} other={{ to: "/register", label: "Register" }}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const data = new FormData(e.currentTarget);
          void run(() =>
            signIn(String(data.get("username")).trim(), String(data.get("password"))),
          );
        }}
      >
        <div>
          <h1>Sign in</h1>
          <p className="hint">Patients, doctors and front desk staff all sign in here.</p>
        </div>
        <Field label="Username" name="username" autoComplete="username" />
        <PasswordField autoComplete="current-password" />
        <ErrorNote>{error}</ErrorNote>
        <button className="button primary wide" disabled={busy}>
          Sign in
        </button>
        <p className="welcome-other">
          New patient? <Link to="/register">Create an account</Link>
        </p>
      </form>
    </Welcome>
  );
}

export function Register() {
  const { signIn } = useAuth();
  const { busy, error, run } = useAction();
  const [step, setStep] = useState<1 | 2>(1);
  const form = useRef<HTMLFormElement>(null);
  const lastStep = useRef(step);

  // Moves to the first box of the step that just opened, but not when the page itself opens.
  useEffect(() => {
    if (lastStep.current === step) return;
    lastStep.current = step;
    form.current?.querySelector<HTMLElement>("fieldset:not([hidden]) input")?.focus();
  }, [step]);

  return (
    <Welcome sign={whatPatientsGet} other={{ to: "/login", label: "Sign in" }}>
      {/* Both steps stay in the form, so going back keeps what was typed. The second one is
          disabled at first, so the browser only checks the boxes that can be seen. */}
      <form
        ref={form}
        onSubmit={(e) => {
          const value = formValues(e);
          if (step === 1) return setStep(2);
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
        <div>
          <h1>Create a patient account</h1>
          <p className="hint">You are signed in straight away, and can then book a visit.</p>
        </div>
        <div className="steps" role="status">
          <p>
            Step {step} of 2: <strong>{step === 1 ? "About you" : "Your login"}</strong>
          </p>
          <span data-done />
          <span data-done={step === 2 || undefined} />
        </div>
        <fieldset className="step" hidden={step !== 1} aria-label="About you">
          <div className="pair">
            <Field label="First name" name="firstName" maxLength={15} autoComplete="given-name" />
            <Field label="Last name" name="lastName" maxLength={15} autoComplete="family-name" />
          </div>
          <Field label="Email" name="email" type="email" maxLength={50} autoComplete="email" />
          <div className="pair">
            <Field label="Phone" name="phone" type="tel" maxLength={30} autoComplete="tel" />
            <Field label="Age" name="age" type="number" min={0} max={100} />
          </div>
        </fieldset>
        <fieldset
          className="step"
          hidden={step !== 2}
          disabled={step !== 2}
          aria-label="Your login"
        >
          <Field
            label="Username"
            name="username"
            minLength={3}
            maxLength={20}
            autoComplete="username"
          />
          <PasswordField
            minLength={6}
            maxLength={40}
            autoComplete="new-password"
            hint="At least 6 characters, with an uppercase letter, a number and one of @ $ ! % * ? & #"
          />
        </fieldset>
        {step === 1 ? (
          <button key="next" className="button primary wide">
            Next
          </button>
        ) : (
          <>
            <ErrorNote>{error}</ErrorNote>
            <div className="step-buttons">
              <button type="button" className="button" disabled={busy} onClick={() => setStep(1)}>
                Back
              </button>
              <button key="create" className="button primary" disabled={busy}>
                {busy ? "Creating…" : "Create account"}
              </button>
            </div>
          </>
        )}
        <p className="welcome-other">
          Already registered? <Link to="/login">Sign in</Link>
        </p>
      </form>
    </Welcome>
  );
}
