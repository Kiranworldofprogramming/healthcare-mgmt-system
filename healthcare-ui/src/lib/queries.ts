import "server-only";
import type { Filter } from "mongodb";
import {
  collections,
  type AppointmentDoc,
  type DoctorDoc,
  type PatientDoc,
} from "@/db";
import type { Appointment, Doctor, Patient } from "./types";

// The mappers list every field by name, so nothing else in a document leaves the server.

export const toDoctor = (doc: DoctorDoc): Doctor => ({
  id: doc._id,
  firstName: doc.firstName.trim(),
  lastName: doc.lastName.trim(),
  email: doc.email,
  phone: doc.phone,
  speciality: doc.speciality,
  yearsOfExperience: doc.yearsOfExperience,
  status: doc.status,
});

export const toPatient = (doc: PatientDoc): Patient => ({
  id: doc._id,
  firstName: doc.firstName.trim(),
  lastName: doc.lastName.trim(),
  email: doc.email,
  phone: doc.phone,
  age: doc.age,
});

export const toAppointment = (doc: AppointmentDoc): Appointment => ({
  id: doc._id,
  appointmentTime: doc.appointmentTime.toISOString().slice(0, 16),
  status: doc.status,
  notes: doc.notes,
  doctorComments: doc.doctorComments ?? "",
  patient: toPatient(doc.patient),
  doctor: toDoctor(doc.doctor),
});

export async function findDoctor(filter: Filter<DoctorDoc>) {
  const doc = await collections().doctors.findOne(filter);
  return doc && toDoctor(doc);
}

export const listDoctors = async () =>
  (await collections().doctors.find().toArray()).map(toDoctor);

export async function findPatient(filter: Filter<PatientDoc>) {
  const doc = await collections().patients.findOne(filter);
  return doc && toPatient(doc);
}

export const listPatients = async () =>
  (await collections().patients.find().toArray()).map(toPatient);

export const listAppointments = async (filter: Filter<AppointmentDoc> = {}) =>
  (await collections().appointments.find(filter).sort({ appointmentTime: 1 }).toArray()).map(
    toAppointment,
  );

/** Saves changes to a doctor and to the copy inside their appointments. */
export async function updateDoctor(id: string, changes: Partial<Omit<DoctorDoc, "_id">>) {
  const { appointments, doctors } = collections();
  const doc = await doctors.findOneAndUpdate(
    { _id: id },
    { $set: changes },
    { returnDocument: "after" },
  );
  if (!doc) return null;
  await appointments.updateMany({ "doctor._id": id }, { $set: { doctor: doc } });
  return toDoctor(doc);
}

/** Saves changes to a patient and to the copy inside their appointments. */
export async function updatePatient(id: string, changes: Partial<Omit<PatientDoc, "_id">>) {
  const { appointments, patients } = collections();
  const doc = await patients.findOneAndUpdate(
    { _id: id },
    { $set: changes },
    { returnDocument: "after" },
  );
  if (!doc) return null;
  await appointments.updateMany({ "patient._id": id }, { $set: { patient: doc } });
  return toPatient(doc);
}
