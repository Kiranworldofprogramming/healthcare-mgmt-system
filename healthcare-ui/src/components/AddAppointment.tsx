"use client";

import { useEffect, useState } from "react";
import Swal from "sweetalert2";
import { fullName, getCurrentTime } from "@/lib/format";
import type { Doctor } from "@/lib/types";
import { addAppointment, getAllDoctors } from "@/services/service";
import { showError } from "./alerts";
import { useSpinner } from "./SpinnerProvider";

export default function AddAppointment() {
  const withSpinner = useSpinner();
  const [doctors, setDoctors] = useState<Doctor[]>([]);
  const [minTime, setMinTime] = useState("");
  const [doctorId, setDoctorId] = useState("");
  const [appointmentTime, setAppointmentTime] = useState("");
  const [notes, setNotes] = useState("");

  useEffect(() => {
    withSpinner(getAllDoctors())
      .then((all) => {
        const available = all.filter((doctor) => doctor.status === "AVAILABLE");
        setDoctors(available);
        setDoctorId(String(available[0]?.id ?? ""));
        setMinTime(getCurrentTime());
      })
      .catch(showError);
  }, [withSpinner]);

  const handleReset = () => {
    setDoctorId(String(doctors[0]?.id ?? ""));
    setAppointmentTime("");
    setNotes("");
  };

  const handleSubmit = async (e: React.SubmitEvent) => {
    e.preventDefault();
    if (doctors.length === 0) {
      Swal.fire({ title: "Sorry, No Doctors available", timer: 2000, icon: "info" });
      return;
    }
    try {
      await withSpinner(addAppointment({ doctorId, appointmentTime, notes }));
      handleReset();
      Swal.fire({ title: "Success", text: "Appointment added", icon: "info" });
    } catch (error) {
      showError(error, "Failed");
    }
  };

  return (
    <div className="content-wrapper row m-0 justify-content-center align-items-content">
      <div className="col-4 my-5">
        <h2>Add appointment</h2>
        <form onSubmit={handleSubmit} onReset={handleReset}>
          <div className="my-4">
            <label htmlFor="doctorId" className="form-label">
              Doctor
            </label>
            <select
              required
              className="form-select"
              id="doctorId"
              value={doctorId}
              onChange={(e) => setDoctorId(e.target.value)}
              disabled={doctors.length === 0}
            >
              {doctors.map((doctor) => (
                <option key={doctor.id} value={doctor.id}>
                  {fullName(doctor)}
                </option>
              ))}
              {doctors.length === 0 && (
                <option value="" disabled>
                  Sorry, No Doctors available
                </option>
              )}
            </select>
          </div>
          <div className="my-4">
            <label htmlFor="appointmentTime" className="form-label">
              Appointment Time
            </label>
            <input
              required
              type="datetime-local"
              className="form-control"
              id="appointmentTime"
              min={minTime}
              value={appointmentTime}
              onChange={(e) => setAppointmentTime(e.target.value)}
            />
          </div>
          <div className="my-4">
            <label htmlFor="notes" className="form-label">
              Notes
            </label>
            <input
              required
              type="text"
              className="form-control"
              id="notes"
              maxLength={200}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
            />
          </div>
          <div className="my-4 d-flex">
            <button className="btn btn-primary" type="submit">
              Submit
            </button>
            <button className="btn btn-danger mx-2" type="reset">
              Reset
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
