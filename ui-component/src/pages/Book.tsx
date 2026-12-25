import { useState } from "react";
import { useNavigate } from "react-router";
import { api } from "../api";
import { useUser } from "../auth";
import { formValues } from "../forms";
import { clock, dayNumber, fullName, monthYear, plural, today, weekday } from "../format";
import { useAction, useLoad } from "../hooks";
import { Avatar, ErrorNote, Field, Loaded, TextArea, useToast } from "../ui";
import { specialitiesOf } from "./Doctors";

export default function Book() {
  const user = useUser();
  const navigate = useNavigate();
  const toast = useToast();
  const state = useLoad(api.doctors);
  const { busy, error, run } = useAction();
  const [speciality, setSpeciality] = useState("");
  const [doctorId, setDoctorId] = useState("");
  const [date, setDate] = useState("");
  const [time, setTime] = useState("");

  if (user.role !== "ROLE_PATIENT") return null;
  return (
    <div className="directory">
      <div className="page-head">
        <h1>Book an appointment</h1>
      </div>
      <Loaded {...state}>
        {(all) => {
          const doctors = all
            .filter((d) => d.status === "AVAILABLE")
            .sort((a, b) => fullName(a).localeCompare(fullName(b)));
          if (doctors.length === 0) {
            return <p className="empty">No doctor is taking appointments now. Check back later.</p>;
          }
          const specialities = specialitiesOf(doctors);
          const chosen = doctors.find((d) => d.id === doctorId);
          // The chosen doctor stays in the list, so the choice is never hidden.
          const shown = doctors.filter(
            (d) => !speciality || d === chosen || d.speciality.trim().toLowerCase() === speciality,
          );
          return (
            <form
              className="booking"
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
              <div className="booking-fields">
                <fieldset>
                  <legend>Choose a doctor</legend>
                  {specialities.length > 1 && (
                    <select
                      aria-label="Speciality"
                      value={speciality}
                      onChange={(e) => setSpeciality(e.target.value)}
                    >
                      <option value="">All specialities</option>
                      {specialities.map(([key, name]) => (
                        <option key={key} value={key}>
                          {name}
                        </option>
                      ))}
                    </select>
                  )}
                  <div className="plates">
                    {shown.map((d) => (
                      <label key={d.id} className="plate-choice">
                        <input
                          type="radio"
                          name="doctorId"
                          value={d.id}
                          checked={d.id === doctorId}
                          onChange={() => setDoctorId(d.id)}
                          required
                        />
                        <Avatar person={d} />
                        <span>
                          <strong>Dr. {fullName(d)}</strong>
                          <span>{d.speciality}</span>
                          <span>{plural(d.yearsOfExperience, "year")} of experience</span>
                        </span>
                      </label>
                    ))}
                  </div>
                </fieldset>
                <fieldset>
                  <legend>Choose a time</legend>
                  <div className="pair">
                    <Field
                      label="Date"
                      name="date"
                      type="date"
                      min={today()}
                      value={date}
                      onChange={(e) => setDate(e.target.value)}
                    />
                    <Field
                      label="Time"
                      name="time"
                      type="time"
                      value={time}
                      onChange={(e) => setTime(e.target.value)}
                    />
                  </div>
                </fieldset>
                <fieldset>
                  <legend>Tell the doctor why</legend>
                  <TextArea label="Reason for your visit" name="notes" maxLength={200} />
                </fieldset>
              </div>

              <section className="booking-summary" aria-label="Your request">
                <div className="plate">
                  <h2>{chosen ? `Dr. ${fullName(chosen)}` : "Your request"}</h2>
                  <p>{chosen ? chosen.speciality : "No doctor chosen yet"}</p>
                </div>
                <div className="plate-body">
                  {date ? (
                    <p className="day-date">
                      <span className="day-number">{dayNumber(`${date}T00:00`)}</span>
                      <span className="day-name">
                        {weekday(`${date}T00:00`)} <span>{monthYear(`${date}T00:00`)}</span>
                      </span>
                    </p>
                  ) : (
                    <p>No date chosen yet</p>
                  )}
                  <p>{time ? `At ${clock(`${today()}T${time}`)}` : "No time chosen yet"}</p>
                  <ErrorNote>{error}</ErrorNote>
                  <button className="button primary wide" disabled={busy}>
                    Request appointment
                  </button>
                  <p className="hint">
                    The doctor confirms or declines your request, and you get an email either way.
                  </p>
                </div>
              </section>
            </form>
          );
        }}
      </Loaded>
    </div>
  );
}
