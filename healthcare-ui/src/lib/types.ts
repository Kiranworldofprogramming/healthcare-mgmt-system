// Types shared by the browser and the server.

export const ROLES = ["ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_PATIENT"] as const;
export type Role = (typeof ROLES)[number];

/** DISABLED means the doctor has left; the record stays for appointment history. */
export const DOCTOR_STATUSES = ["AVAILABLE", "NOT_AVAILABLE", "DISABLED"] as const;
export type DoctorStatus = (typeof DOCTOR_STATUSES)[number];

export const APPOINTMENT_STATUSES = ["PENDING", "CONFIRMED", "COMPLETED", "REJECTED"] as const;
export type AppointmentStatus = (typeof APPOINTMENT_STATUSES)[number];

export interface Doctor {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  speciality: string;
  yearsOfExperience: number;
  status: DoctorStatus;
}

export interface Patient {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  age: number;
}

export interface Appointment {
  id: string;
  appointmentTime: string;
  status: AppointmentStatus;
  notes: string;
  doctorComments: string;
  patient: Patient;
  doctor: Doctor;
}

/** The signed-in user. `profile` is null for admins. */
export type SessionUser =
  | { id: string; username: string; role: "ROLE_ADMIN"; profile: null }
  | { id: string; username: string; role: "ROLE_DOCTOR"; profile: Doctor }
  | { id: string; username: string; role: "ROLE_PATIENT"; profile: Patient };
