import { useState } from "react";
import { useNavigate } from "react-router";
import { api } from "../api";
import { useUser } from "../auth";
import { formValues } from "../forms";
import { fullName, plural, today } from "../format";
import { useAction, useLoad } from "../hooks";
import { ErrorNote, Field, Loaded, TextArea, useToast } from "../ui";

export default function Book() {
  const user = useUser();
  const navigate = useNavigate();
  const toast = useToast();
  const state = useLoad(api.doctors);
  const { busy, error, run } = useAction();
  const [date, setDate] = useState("");

  if (user.role !== "ROLE_PATIENT") return null;
  return (
    <>
      <div className="page-head">
        <h1>Book an appointment</h1>
      </div>
      <Loaded {...state}>
        {(all) => {
          const doctors = all.filter((d) => d.status === "AVAILABLE");
          if (doctors.length === 0) {
            return <p className="empty">No doctor is taking appointments now. Check back later.</p>;
          }
          return (
            <form
              className="narrow"
              onSubmit={(e) => {
                const value = formValues(e);
                void run(async () => {
                  const appointmentTime = `${value("date")}T${value("time")}`;
                  if (new Date(appointmentTime) <= new Date()) {
                    throw new Error("That time has already passed. Choose a later one.");
                  }
                  await api.book(user.profile, {
                    doctorId: value("doctorId"),
                    appointmentTime,
                    notes: value("notes"),
                  });
                  toast("Request sent to the doctor");
                  navigate("/");
                });
              }}
            >
              <fieldset className="choices">
                <legend>Doctor</legend>
                {doctors.map((d) => (
                  <label key={d.id}>
                    <input type="radio" name="doctorId" value={d.id} required />
                    <span>
                      <strong>Dr. {fullName(d)}</strong>
                      {d.speciality}, {plural(d.yearsOfExperience, "year")} of experience
                    </span>
                  </label>
                ))}
              </fieldset>
              <div className="pair">
                <Field
                  label="Date"
                  name="date"
                  type="date"
                  min={today()}
                  value={date}
                  onChange={(e) => setDate(e.target.value)}
                />
                <Field label="Time" name="time" type="time" />
              </div>
              <TextArea label="Reason for your visit" name="notes" maxLength={200} />
              <ErrorNote>{error}</ErrorNote>
              <div className="actions">
                <button className="button primary" disabled={busy}>
                  Request appointment
                </button>
              </div>
              <p className="hint">The doctor confirms or declines your request.</p>
            </form>
          );
        }}
      </Loaded>
    </>
  );
}
