import type { SubmitEvent, ReactNode } from "react";
import type { DoctorInput, PatientInput } from "./api";
import { useAction } from "./hooks";
import type { Doctor, NewLogin, Patient } from "./types";
import { Dialog, ErrorNote, Field } from "./ui";

/** Reads a submitted form as trimmed text values. */
export function formValues(e: SubmitEvent<HTMLFormElement>) {
  e.preventDefault();
  const data = new FormData(e.currentTarget);
  return (name: string) => String(data.get(name) ?? "").trim();
}

function PersonFields({ person }: { person?: Doctor | Patient }) {
  return (
    <>
      <div className="pair">
        <Field
          label="First name"
          name="firstName"
          maxLength={15}
          defaultValue={person?.firstName}
          autoComplete="off"
        />
        <Field
          label="Last name"
          name="lastName"
          maxLength={15}
          defaultValue={person?.lastName}
          autoComplete="off"
        />
      </div>
      <div className="pair">
        <Field
          label="Email"
          name="email"
          type="email"
          maxLength={50}
          defaultValue={person?.email}
          autoComplete="off"
          readOnly={Boolean(person)}
          hint={person && "This links to the login, so it can't be changed."}
        />
        <Field
          label="Phone"
          name="phone"
          type="tel"
          maxLength={30}
          defaultValue={person?.phone}
          autoComplete="off"
        />
      </div>
    </>
  );
}

interface SaveFormProps {
  submitLabel: string;
  onSubmit: (value: (name: string) => string) => Promise<void>;
  children: ReactNode;
}

function SaveForm({ submitLabel, onSubmit, children }: SaveFormProps) {
  const { busy, error, run } = useAction();
  return (
    <form
      onSubmit={(e) => {
        const value = formValues(e);
        void run(() => onSubmit(value));
      }}
    >
      {children}
      <ErrorNote>{error}</ErrorNote>
      <div className="actions">
        <button className="button primary" disabled={busy}>
          {submitLabel}
        </button>
      </div>
    </form>
  );
}

const personValues = (value: (name: string) => string) => ({
  firstName: value("firstName"),
  lastName: value("lastName"),
  email: value("email"),
  phone: value("phone"),
});

export function PatientForm({
  patient,
  submitLabel,
  onSave,
}: {
  patient?: Patient;
  submitLabel: string;
  onSave: (input: PatientInput) => Promise<void>;
}) {
  return (
    <SaveForm
      submitLabel={submitLabel}
      onSubmit={(value) => onSave({ ...personValues(value), age: Number(value("age")) })}
    >
      <PersonFields person={patient} />
      <Field label="Age" name="age" type="number" min={0} max={100} defaultValue={patient?.age} />
    </SaveForm>
  );
}

export function DoctorForm({
  doctor,
  submitLabel,
  onSave,
}: {
  doctor?: Doctor;
  submitLabel: string;
  onSave: (input: DoctorInput) => Promise<void>;
}) {
  return (
    <SaveForm
      submitLabel={submitLabel}
      onSubmit={(value) =>
        onSave({
          ...personValues(value),
          speciality: value("speciality"),
          yearsOfExperience: Number(value("yearsOfExperience")),
          status: value("status") as Doctor["status"],
        })
      }
    >
      <PersonFields person={doctor} />
      <Field
        label="Speciality"
        name="speciality"
        maxLength={200}
        defaultValue={doctor?.speciality}
      />
      <div className="pair">
        <Field
          label="Years of experience"
          name="yearsOfExperience"
          type="number"
          min={0}
          max={80}
          defaultValue={doctor?.yearsOfExperience}
        />
        <div className="field">
          <label htmlFor="doctor-status">Status</label>
          <select id="doctor-status" name="status" defaultValue={doctor?.status ?? "AVAILABLE"}>
            <option value="AVAILABLE">Taking appointments</option>
            <option value="NOT_AVAILABLE">Away</option>
            {doctor?.status === "DISABLED" && <option value="DISABLED">Left the hospital</option>}
          </select>
        </div>
      </div>
    </SaveForm>
  );
}

/** Shows a new login's temporary password. It is not stored anywhere that can be read again. */
export function NewLoginDialog({
  name,
  login,
  onClose,
}: {
  name: string;
  login: NewLogin;
  onClose: () => void;
}) {
  if ("problem" in login) {
    return (
      <Dialog title={`${name} was added without a new login`} onClose={onClose}>
        <p>The record is saved, but creating a login failed: {login.problem}</p>
        <div className="actions">
          <button className="button primary" onClick={onClose}>
            Done
          </button>
        </div>
      </Dialog>
    );
  }
  return (
    <Dialog title={`${name} can now sign in`} onClose={onClose}>
      <p>Copy these details and pass them on. The password is not shown again.</p>
      <dl className="credentials">
        <dt>Username</dt>
        <dd>{login.username}</dd>
        <dt>Temporary password</dt>
        <dd>{login.temporaryPassword}</dd>
      </dl>
      <div className="actions">
        <button className="button primary" onClick={onClose}>
          Done
        </button>
      </div>
    </Dialog>
  );
}
