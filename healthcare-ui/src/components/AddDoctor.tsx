"use client";

import { useState } from "react";
import Swal from "sweetalert2";
import { addDoctor, type DoctorInput } from "@/services/service";
import { showError } from "./alerts";
import { useSpinner } from "./SpinnerProvider";

const initialDoctor: DoctorInput = {
  firstName: "",
  lastName: "",
  email: "",
  phone: "",
  speciality: "",
  yearsOfExperience: 0,
  status: "AVAILABLE",
};

const fields = [
  { id: "firstName", label: "First Name", type: "text", maxLength: 15 },
  { id: "lastName", label: "Last Name", type: "text", maxLength: 15 },
  { id: "email", label: "Email", type: "email", maxLength: 50 },
  { id: "phone", label: "Phone", type: "text", maxLength: 30 },
  { id: "speciality", label: "Speciality", type: "text", maxLength: 200 },
  { id: "yearsOfExperience", label: "Years of Experience", type: "number", maxLength: undefined },
] as const;

export default function AddDoctor() {
  const withSpinner = useSpinner();
  const [doctor, setDoctor] = useState(initialDoctor);

  const handleReset = () => setDoctor(initialDoctor);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const { id, value } = e.target;
    setDoctor((previous) => ({ ...previous, [id]: value }));
  };

  const handleSubmit = async (e: React.SubmitEvent) => {
    e.preventDefault();
    try {
      const { login } = await withSpinner(addDoctor(doctor));
      handleReset();
      Swal.fire({
        title: "Doctor added",
        text: `Username: ${login.username}, temporary password: ${login.temporaryPassword} (copy it now, it is not shown again)`,
        icon: "info",
      });
    } catch (error) {
      showError(error, "Failed");
    }
  };

  return (
    <div className="content-wrapper row m-0 justify-content-center align-items-content">
      <div className="col-4 my-5">
        <h2>Add Doctor</h2>
        <form onSubmit={handleSubmit} onReset={handleReset}>
          {fields.map(({ id, label, type, maxLength }) => (
            <div className="my-4" key={id}>
              <label htmlFor={id} className="form-label">
                {label}
              </label>
              <input
                required
                id={id}
                type={type}
                maxLength={maxLength}
                min={type === "number" ? 0 : undefined}
                className="form-control"
                value={doctor[id]}
                onChange={handleChange}
              />
            </div>
          ))}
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
