"use client";

import { useEffect, useState } from "react";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { faList, faUser } from "@fortawesome/free-solid-svg-icons";
import { fullName } from "@/lib/format";
import type { Appointment, Patient } from "@/lib/types";
import { getAllAppointmentsByPatient, getAllPatients } from "@/services/service";
import { showError } from "./alerts";
import AppointmentsModal from "./AppointmentsModal";
import IconButton from "./IconButton";
import { useSpinner } from "./SpinnerProvider";

export default function Patients() {
  const withSpinner = useSpinner();
  const [patients, setPatients] = useState<Patient[]>([]);
  const [appointments, setAppointments] = useState<Appointment[] | null>(null);

  useEffect(() => {
    withSpinner(getAllPatients()).then(setPatients).catch(showError);
  }, [withSpinner]);

  const handleShow = (id: string) =>
    withSpinner(getAllAppointmentsByPatient(id)).then(setAppointments).catch(showError);

  return (
    <div>
      {patients.map((patient) => (
        <div key={patient.id} className="card my-2 w-100" style={{ border: "2px solid green" }}>
          <div className="card-body">
            <div className="d-flex justify-content-between">
              <div>
                <h5 className="card-title">
                  <FontAwesomeIcon icon={faUser} className="mx-1" />
                  {fullName(patient)}
                </h5>
                <p className="card-text m-0">
                  Email: {patient.email} <br />
                  Phone: {patient.phone} <br />
                  Age: {patient.age}
                </p>
              </div>
              <div className="d-flex flex-column align-items-center justify-content-between">
                <IconButton
                  icon={faList}
                  label="Show appointments"
                  onClick={() => handleShow(patient.id)}
                />
              </div>
            </div>
          </div>
        </div>
      ))}
      {appointments && (
        <AppointmentsModal appointments={appointments} onClose={() => setAppointments(null)} />
      )}
    </div>
  );
}
