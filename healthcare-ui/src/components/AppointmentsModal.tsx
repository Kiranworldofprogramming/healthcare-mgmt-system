import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { faCalendar, faClock, faUser } from "@fortawesome/free-solid-svg-icons";
import { formatDate, formatTime, fullName, isPast } from "@/lib/format";
import type { Appointment } from "@/lib/types";
import Modal from "./Modal";

function borderColor({ appointmentTime, status }: Appointment) {
  if (isPast(appointmentTime)) return "blue";
  if (status === "PENDING") return "yellow";
  if (status === "CONFIRMED") return "green";
  return "red";
}

interface AppointmentsModalProps {
  appointments: Appointment[];
  onClose: () => void;
}

/** Read-only list of one doctor's or one patient's appointments. */
export default function AppointmentsModal({ appointments, onClose }: AppointmentsModalProps) {
  return (
    <Modal title="Appointment" onClose={onClose}>
      {appointments.length === 0 && <p className="m-0">No appointments</p>}
      {appointments.map((appointment) => (
        <div
          key={appointment.id}
          className="card my-2 w-100"
          style={{ border: `2px solid ${borderColor(appointment)}` }}
        >
          <div className="card-body">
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
          </div>
        </div>
      ))}
    </Modal>
  );
}
