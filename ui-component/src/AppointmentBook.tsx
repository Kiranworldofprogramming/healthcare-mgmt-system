import { useState, type ReactNode } from "react";
import { api } from "./api";
import { formValues } from "./forms";
import {
  clock,
  dateAndTime,
  dayNumber,
  fullName,
  isPast,
  monthYear,
  plural,
  relativeDay,
  weekday,
} from "./format";
import { useAction } from "./hooks";
import { Details, PopCard } from "./PopCard";
import PrescribeDialog from "./pharmacy/PrescribeDialog";
import type { Appointment, AppointmentStatus, User } from "./types";
import { ConfirmDialog, Dialog, ErrorNote, TextArea, useToast } from "./ui";

const statusLabels: Record<AppointmentStatus, string> = {
  PENDING: "Waiting for reply",
  CONFIRMED: "Confirmed",
  COMPLETED: "Completed",
  REJECTED: "Cancelled",
};

function VisitNotesDialog({
  appointment,
  onSaved,
  onClose,
}: {
  appointment: Appointment;
  onSaved: () => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  return (
    <Dialog title={`Complete visit for ${fullName(appointment.patient)}`} onClose={onClose}>
      <p>
        {dateAndTime(appointment.appointmentTime)}. Reason for visit: {appointment.notes}
      </p>
      <form
        onSubmit={(e) => {
          const value = formValues(e);
          void run(async () => {
            await api.updateAppointment(appointment, "COMPLETED", value("doctorComments"));
            onSaved();
          });
        }}
      >
        <TextArea label="Notes for the patient" name="doctorComments" maxLength={200} />
        <ErrorNote>{error}</ErrorNote>
        <div className="actions">
          <button className="button primary" disabled={busy}>
            Complete visit
          </button>
        </div>
      </form>
    </Dialog>
  );
}

function Entry({
  appointment,
  user,
  onChanged,
}: {
  appointment: Appointment;
  user: User;
  onChanged?: () => void;
}) {
  const toast = useToast();
  const { busy, error, run } = useAction();
  const [open, setOpen] = useState<"cancel" | "complete" | "prescribe" | null>(null);
  const { status, patient, doctor } = appointment;
  const past = isPast(appointment);
  const isPatient = user.role === "ROLE_PATIENT";

  const done = (message: string) => {
    setOpen(null);
    toast(message);
    onChanged?.();
  };
  const cancel = async () => {
    await api.updateAppointment(appointment, "REJECTED");
    done(isPatient || status === "CONFIRMED" ? "Appointment cancelled" : "Appointment declined");
  };
  const confirm = () =>
    run(async () => {
      await api.updateAppointment(appointment, "CONFIRMED");
      done("Appointment confirmed");
    });

  // The services accept any status change, so these buttons decide what each role can do.
  const actions: ReactNode[] = [];
  if (onChanged) {
    if (!isPatient && status === "PENDING" && !past) {
      actions.push(
        <button key="confirm" className="button primary" disabled={busy} onClick={confirm}>
          Confirm
        </button>,
      );
    }
    if (user.role === "ROLE_DOCTOR" && status === "CONFIRMED") {
      actions.push(
        <button key="complete" className="button primary" onClick={() => setOpen("complete")}>
          Complete visit
        </button>,
      );
    }
    if (user.role === "ROLE_DOCTOR" && (status === "CONFIRMED" || status === "COMPLETED")) {
      actions.push(
        <button key="prescribe" className="button" onClick={() => setOpen("prescribe")}>
          Prescribe
        </button>,
      );
    }
    if (!isPatient && status === "PENDING") {
      actions.push(
        <button key="decline" className="text-button" onClick={() => setOpen("cancel")}>
          Decline
        </button>,
      );
    }
    if (
      (isPatient && !past && (status === "PENDING" || status === "CONFIRMED")) ||
      (user.role === "ROLE_ADMIN" && status === "CONFIRMED")
    ) {
      actions.push(
        <button key="cancel" className="text-button" onClick={() => setOpen("cancel")}>
          Cancel
        </button>,
      );
    }
  }
  const declining = !isPatient && status === "PENDING";

  return (
    <PopCard
      className="entry"
      status={status}
      name={isPatient ? `Dr. ${fullName(doctor)}` : fullName(patient)}
      more={
        <Details
          rows={[
            ["When", dateAndTime(appointment.appointmentTime)],
            ["Speciality", isPatient && doctor.speciality],
            ["Experience", isPatient && plural(doctor.yearsOfExperience, "year")],
            ["Patient's age", !isPatient && String(patient.age)],
            ["Phone", !isPatient && <a href={`tel:${patient.phone}`}>{patient.phone}</a>],
            ["Email", !isPatient && <a href={`mailto:${patient.email}`}>{patient.email}</a>],
            ["Doctor", user.role === "ROLE_ADMIN" && `Dr. ${fullName(doctor)}, ${doctor.speciality}`],
          ]}
        />
      }
      after={
        <>
          {open === "complete" && (
            <VisitNotesDialog
              appointment={appointment}
              onSaved={() => done("Visit completed")}
              onClose={() => setOpen(null)}
            />
          )}
          {open === "prescribe" && (
            <PrescribeDialog
              appointment={appointment}
              onSaved={() => done("Prescription sent to the pharmacy")}
              onClose={() => setOpen(null)}
            />
          )}
          {open === "cancel" && (
            <ConfirmDialog
              title={declining ? "Decline this appointment?" : "Cancel this appointment?"}
              confirmLabel={declining ? "Decline appointment" : "Cancel appointment"}
              cancelLabel="Keep it"
              onConfirm={cancel}
              onClose={() => setOpen(null)}
            >
              {fullName(patient)} with Dr. {fullName(doctor)} on{" "}
              {dateAndTime(appointment.appointmentTime)}. This cannot be undone.
            </ConfirmDialog>
          )}
        </>
      }
    >
      {(title) => (
        <>
          <time className="entry-tile" dateTime={appointment.appointmentTime}>
            {clock(appointment.appointmentTime)}
          </time>
          <div className="entry-body">
            <h3>{title}</h3>
            <p className="entry-who">
              {user.role === "ROLE_ADMIN" && `With Dr. ${fullName(doctor)}, ${doctor.speciality}`}
              {user.role === "ROLE_DOCTOR" && `Age ${patient.age}, ${patient.phone}`}
              {isPatient && doctor.speciality}
            </p>
            <p>{appointment.notes}</p>
            {appointment.doctorComments && (
              <p className="entry-comments">
                <strong>Doctor's notes:</strong> {appointment.doctorComments}
              </p>
            )}
            <ErrorNote>{error}</ErrorNote>
          </div>
          <div className="entry-side">
            <span className="status">{statusLabels[status]}</span>
            {actions.length > 0 && <div className="entry-actions">{actions}</div>}
          </div>
        </>
      )}
    </PopCard>
  );
}

interface AppointmentBookProps {
  appointments: Appointment[];
  user: User;
  /** Called after a change. Leave out for a read-only list. */
  onChanged?: () => void;
}

/** Appointments grouped under their day, in the order given. */
export default function AppointmentBook({ appointments, user, onChanged }: AppointmentBookProps) {
  const days = Map.groupBy(appointments, (a) => a.appointmentTime.slice(0, 10));
  return (
    <div className="book">
      {[...days].map(([day, entries]) => {
        const first = entries[0].appointmentTime;
        const near = relativeDay(day);
        return (
          <section className="day" key={day}>
            <h2 className="day-date">
              <span className="day-number">{dayNumber(first)}</span>{" "}
              <span className="day-name">
                {near ? `${near}, ${weekday(first)}` : weekday(first)} <span>{monthYear(first)}</span>
              </span>
            </h2>
            <ul>
              {entries.map((a) => (
                <Entry key={a.id} appointment={a} user={user} onChanged={onChanged} />
              ))}
            </ul>
          </section>
        );
      })}
    </div>
  );
}
