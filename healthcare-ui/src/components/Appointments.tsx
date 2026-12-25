"use client";

import { useCallback, useEffect, useState } from "react";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import {
  faCalendar,
  faCancel,
  faCheck,
  faClock,
  faPencil,
  faStickyNote,
  faTrash,
  faUser,
  faUserDoctor,
} from "@fortawesome/free-solid-svg-icons";
import { formatDate, formatTime, fullName, isPast } from "@/lib/format";
import type {
  Appointment,
  AppointmentStatus,
  Doctor,
  DoctorStatus,
  SessionUser,
} from "@/lib/types";
import {
  getAllAppointments,
  getAllAppointmentsByDoctor,
  getAllAppointmentsByPatient,
  updateAppointment,
} from "@/services/service";
import { showError } from "./alerts";
import IconButton from "./IconButton";
import Modal from "./Modal";
import { useSpinner } from "./SpinnerProvider";

const doctorStatusLabels: Record<DoctorStatus, string> = {
  AVAILABLE: "Available",
  NOT_AVAILABLE: "Not Available",
  DISABLED: "Left the hospital",
};

function borderColor({ appointmentTime, status }: Appointment) {
  if (status === "PENDING") return "yellow";
  if (status === "CONFIRMED") return "purple";
  if (status === "COMPLETED") return "green";
  return isPast(appointmentTime) ? "blue" : "red";
}

function DoctorModal({ doctor, onClose }: { doctor: Doctor; onClose: () => void }) {
  return (
    <Modal title="Doctor" onClose={onClose}>
      <div className="my-2">
        <h4>{fullName(doctor)}</h4>
        <em>{doctor.speciality}</em>
      </div>
      <p className="my-1">Email: {doctor.email}</p>
      <p className="my-1">Phone: {doctor.phone}</p>
      <p className="my-1">Status: {doctorStatusLabels[doctor.status]}</p>
    </Modal>
  );
}

interface CheckupModalProps {
  appointment: Appointment;
  onSave: (doctorComments: string) => void;
  onClose: () => void;
}

function CheckupModal({ appointment, onSave, onClose }: CheckupModalProps) {
  const [doctorComments, setDoctorComments] = useState("");

  return (
    <Modal title="Appointment" onClose={onClose}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          onSave(doctorComments);
        }}
      >
        <div className="my-4">
          <label htmlFor="patientName" className="form-label">
            Patient Name:
          </label>
          <input
            className="form-control"
            id="patientName"
            value={fullName(appointment.patient)}
            disabled
          />
        </div>
        <div className="my-4">
          <label htmlFor="appointmentTime" className="form-label">
            Appointment Time
          </label>
          <input
            type="datetime-local"
            className="form-control"
            id="appointmentTime"
            value={appointment.appointmentTime}
            disabled
          />
        </div>
        <div className="my-4">
          <label htmlFor="notes" className="form-label">
            Patient Comments:
          </label>
          <textarea
            rows={3}
            className="form-control"
            id="notes"
            value={appointment.notes}
            disabled
          />
        </div>
        <div className="my-4">
          <label htmlFor="doctorComments" className="form-label">
            Doctor Comments:
          </label>
          <input
            required
            className="form-control"
            id="doctorComments"
            maxLength={200}
            value={doctorComments}
            onChange={(e) => setDoctorComments(e.target.value)}
          />
        </div>
        <div className="my-4 d-flex">
          <button className="btn btn-success" type="submit">
            Update
          </button>
        </div>
      </form>
    </Modal>
  );
}

export default function Appointments({ user }: { user: SessionUser }) {
  const withSpinner = useSpinner();
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [shownDoctor, setShownDoctor] = useState<Doctor | null>(null);
  const [checkup, setCheckup] = useState<Appointment | null>(null);
  const { role } = user;
  const profileId = user.profile?.id;

  const load = useCallback(() => {
    if (role === "ROLE_PATIENT" && profileId) return getAllAppointmentsByPatient(profileId);
    if (role === "ROLE_DOCTOR" && profileId) return getAllAppointmentsByDoctor(profileId);
    return getAllAppointments();
  }, [role, profileId]);

  useEffect(() => {
    withSpinner(load()).then(setAppointments).catch(showError);
  }, [withSpinner, load]);

  const update = async (id: string, status: AppointmentStatus, doctorComments?: string) => {
    try {
      setAppointments(
        await withSpinner(updateAppointment(id, { status, doctorComments }).then(load)),
      );
      setCheckup(null);
    } catch (error) {
      showError(error, "Failed to update");
    }
  };

  return (
    <div>
      {appointments.map((appointment) => {
        const { id, status } = appointment;
        const upcoming = !isPast(appointment.appointmentTime);
        return (
          <div
            key={id}
            className="card my-2 w-100"
            style={{ border: `2px solid ${borderColor(appointment)}` }}
          >
            <div className="card-body">
              <div className="d-flex justify-content-between">
                <div>
                  <h5 className="card-title">
                    <FontAwesomeIcon icon={faUser} className="mx-1" />
                    {fullName(appointment.patient)}
                  </h5>
                  <p className="card-text m-0">
                    <FontAwesomeIcon icon={faCalendar} className="mx-1" />{" "}
                    {formatDate(appointment.appointmentTime)} <br />
                    <FontAwesomeIcon icon={faClock} className="mx-1" />{" "}
                    {formatTime(appointment.appointmentTime)}
                  </p>
                  <p className="card-text m-0">
                    <FontAwesomeIcon icon={faStickyNote} className="mx-1" />
                    {appointment.notes.slice(0, 40)}
                  </p>
                </div>
                <div className="d-flex flex-column justify-content-between align-items-center">
                  {role !== "ROLE_DOCTOR" && (
                    <IconButton
                      icon={faUserDoctor}
                      label="Show doctor"
                      onClick={() => setShownDoctor(appointment.doctor)}
                    />
                  )}
                  {role === "ROLE_PATIENT" &&
                    upcoming &&
                    (status === "PENDING" || status === "CONFIRMED") && (
                      <IconButton
                        icon={faTrash}
                        label="Cancel appointment"
                        onClick={() => update(id, "REJECTED")}
                      />
                    )}
                  {role === "ROLE_DOCTOR" && upcoming && status === "CONFIRMED" && (
                    <IconButton
                      icon={faPencil}
                      label="Add comments"
                      onClick={() => setCheckup(appointment)}
                    />
                  )}
                  {role === "ROLE_DOCTOR" && upcoming && status === "PENDING" && (
                    <div>
                      <IconButton
                        icon={faCancel}
                        label="Reject"
                        onClick={() => update(id, "REJECTED")}
                      />
                      <IconButton
                        icon={faCheck}
                        label="Confirm"
                        onClick={() => update(id, "CONFIRMED")}
                      />
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        );
      })}
      {shownDoctor && <DoctorModal doctor={shownDoctor} onClose={() => setShownDoctor(null)} />}
      {checkup && (
        <CheckupModal
          appointment={checkup}
          onSave={(comments) => update(checkup.id, "COMPLETED", comments)}
          onClose={() => setCheckup(null)}
        />
      )}
    </div>
  );
}
