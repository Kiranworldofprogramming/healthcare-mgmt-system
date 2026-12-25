"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import type { Doctor, SessionUser } from "@/lib/types";
import { updateDoctor } from "@/services/service";
import { showError } from "./alerts";
import Appointments from "./Appointments";
import Doctors from "./Doctors";
import Patients from "./Patients";
import { useSpinner } from "./SpinnerProvider";

function AvailabilityToggle({ doctor }: { doctor: Doctor }) {
  const router = useRouter();
  const withSpinner = useSpinner();
  const [available, setAvailable] = useState(doctor.status === "AVAILABLE");

  const toggle = async () => {
    const { id, ...details } = doctor;
    try {
      const updated = await withSpinner(
        updateDoctor(id, { ...details, status: available ? "NOT_AVAILABLE" : "AVAILABLE" }),
      );
      setAvailable(updated.status === "AVAILABLE");
      router.refresh(); // Keeps the server-provided profile in step.
    } catch (error) {
      showError(error, "Not updated");
    }
  };

  return (
    <div className="form-check d-inline">
      <input
        className="form-check-input"
        type="checkbox"
        id="availableCheck"
        onChange={toggle}
        checked={available}
      />
      <label className="form-check-label" htmlFor="availableCheck">
        Available
      </label>
    </div>
  );
}

export default function Home({ user }: { user: SessionUser }) {
  const [section, setSection] = useState("Appointments");
  const isAdmin = user.role === "ROLE_ADMIN";

  return (
    <div className="content-wrapper d-flex m-0 align-items-center justify-content-center">
      <div className="w-50" style={{ maxHeight: "80vh", overflowY: "auto" }}>
        <div className="d-flex m-0 align-items-center justify-content-between">
          <select
            className="form-select w-25"
            style={{ border: "2px solid skyblue" }}
            aria-label="Section"
            value={section}
            onChange={(e) => setSection(e.target.value)}
          >
            {isAdmin && <option value="Doctors">Doctors</option>}
            <option value="Appointments">Appointments</option>
            {isAdmin && <option value="Patients">Patients</option>}
          </select>
          {user.role === "ROLE_DOCTOR" && <AvailabilityToggle doctor={user.profile} />}
        </div>
        {section === "Doctors" ? (
          <Doctors />
        ) : section === "Patients" ? (
          <Patients />
        ) : (
          <Appointments user={user} />
        )}
      </div>
    </div>
  );
}
