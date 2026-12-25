"use client";

import { useEffect, useState } from "react";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { faList, faTrash, faUser } from "@fortawesome/free-solid-svg-icons";
import Swal from "sweetalert2";
import { fullName } from "@/lib/format";
import type { Appointment, Doctor, DoctorStatus } from "@/lib/types";
import { deleteDoctorById, getAllAppointmentsByDoctor, getAllDoctors } from "@/services/service";
import { showError } from "./alerts";
import AppointmentsModal from "./AppointmentsModal";
import IconButton from "./IconButton";
import { useSpinner } from "./SpinnerProvider";

const borderColors: Record<DoctorStatus, string> = {
  AVAILABLE: "green",
  NOT_AVAILABLE: "yellow",
  DISABLED: "red",
};

export default function Doctors() {
  const withSpinner = useSpinner();
  const [doctors, setDoctors] = useState<Doctor[]>([]);
  const [appointments, setAppointments] = useState<Appointment[] | null>(null);

  useEffect(() => {
    withSpinner(getAllDoctors()).then(setDoctors).catch(showError);
  }, [withSpinner]);

  const handleShow = (id: string) =>
    withSpinner(getAllAppointmentsByDoctor(id)).then(setAppointments).catch(showError);

  const handleDelete = async (id: string) => {
    const { isConfirmed } = await Swal.fire({
      title: "Confirm",
      text: "Do you want to delete",
      icon: "question",
      confirmButtonText: "Go Ahead",
      showCancelButton: true,
    });
    if (!isConfirmed) return;
    try {
      setDoctors(await withSpinner(deleteDoctorById(id).then(getAllDoctors)));
    } catch (error) {
      showError(error);
    }
  };

  return (
    <div>
      {doctors.map((doctor) => (
        <div
          key={doctor.id}
          className="card my-2 w-100"
          style={{ border: `2px solid ${borderColors[doctor.status]}` }}
        >
          <div className="card-body">
            <div className="d-flex justify-content-between">
              <div>
                <h5 className="card-title">
                  <FontAwesomeIcon icon={faUser} className="mx-1" />
                  {fullName(doctor)}
                </h5>
                <h6 className="card-subtitle mb-2 text-muted">{doctor.speciality}</h6>
                <p className="card-text m-0">
                  Email: {doctor.email} <br />
                  Phone: {doctor.phone}
                </p>
              </div>
              <div className="d-flex flex-column align-items-center justify-content-between">
                <IconButton
                  icon={faList}
                  label="Show appointments"
                  onClick={() => handleShow(doctor.id)}
                />
                {doctor.status !== "DISABLED" && (
                  <IconButton
                    icon={faTrash}
                    label="Delete doctor"
                    onClick={() => handleDelete(doctor.id)}
                  />
                )}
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
