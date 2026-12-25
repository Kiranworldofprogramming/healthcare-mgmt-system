import axios from "axios";
import type { Appointment, AppointmentStatus, Doctor, Patient, SessionUser } from "@/lib/types";
import api from "./axiosInstance";

export type DoctorInput = Omit<Doctor, "id">;
export type SignUpInput = Omit<Patient, "id"> & { username: string; password: string };
export interface AppointmentInput {
  doctorId: string;
  appointmentTime: string;
  notes: string;
}
export interface NewDoctorResult {
  data: Doctor;
  login: { username: string; temporaryPassword: string };
}

/** The message the API sent with an error, or a fallback. */
export const errorMessage = (error: unknown, fallback = "Something went wrong") =>
  (axios.isAxiosError<{ message?: string }>(error) && error.response?.data?.message) || fallback;

export const signIn = async (username: string, password: string) =>
  (await api.post<SessionUser>("/auth/signin", { username, password })).data;

export const signUp = (input: SignUpInput) => api.post("/auth/signup", input);

export const signOut = () => api.post("/auth/logout");

export const getAllDoctors = async () => (await api.get<{ data: Doctor[] }>("/v1/doctor/all")).data.data;

export const addDoctor = async (doctor: DoctorInput) =>
  (await api.post<NewDoctorResult>("/v1/doctor", doctor)).data;

export const updateDoctor = async (id: string, doctor: DoctorInput) =>
  (await api.put<{ data: Doctor }>(`/v1/doctor/${id}`, doctor)).data.data;

export const deleteDoctorById = (id: string) => api.delete(`/v1/doctor/${id}`);

export const getAllPatients = async () =>
  (await api.get<{ data: Patient[] }>("/v1/patient/all")).data.data;

export const getAllAppointments = async () =>
  (await api.get<Appointment[]>("/v1/appointments/all")).data;

export const getAllAppointmentsByDoctor = async (doctorId: string) =>
  (await api.get<Appointment[]>(`/v1/appointments/doctor/${doctorId}`)).data;

export const getAllAppointmentsByPatient = async (patientId: string) =>
  (await api.get<Appointment[]>(`/v1/appointments/patient/${patientId}`)).data;

export const addAppointment = async (appointment: AppointmentInput) =>
  (await api.post<Appointment>("/v1/appointments/create", appointment)).data;

export const updateAppointment = async (
  id: string,
  changes: { status: AppointmentStatus; doctorComments?: string },
) => (await api.put<Appointment>("/v1/appointments", { id, ...changes })).data;
