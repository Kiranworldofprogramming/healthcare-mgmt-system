import { randomUUID } from "node:crypto";
import { after, NextResponse } from "next/server";
import { collections, type AppointmentDoc } from "@/db";
import { ApiError, forbidden, readBody, withRoles } from "@/lib/api";
import { notify } from "@/lib/notifications";
import { toAppointment } from "@/lib/queries";
import { newAppointmentSchema } from "@/lib/validation";

const TWELVE_HOURS = 12 * 60 * 60 * 1000;

// The patient always comes from the session, never from the request body.
export const POST = withRoles(["ROLE_PATIENT"], async ({ request, user }) => {
  if (user.role !== "ROLE_PATIENT") throw forbidden();
  const input = await readBody(request, newAppointmentSchema);

  // The time has no zone, so only reject what is already past in every time zone.
  // The booking form does the exact check in the patient's own zone.
  const appointmentTime = new Date(`${input.appointmentTime}Z`);
  if (appointmentTime.getTime() < Date.now() - TWELVE_HOURS) {
    throw new ApiError(400, "Choose a time in the future");
  }
  const { appointments, doctors, patients } = collections();
  const doctor = await doctors.findOne({ _id: input.doctorId });
  if (doctor?.status !== "AVAILABLE") throw new ApiError(409, "That doctor is not available");
  const patient = await patients.findOne({ _id: user.profile.id });
  if (!patient) throw forbidden();

  const doc: AppointmentDoc = {
    _id: randomUUID(),
    patient,
    doctor,
    appointmentTime,
    status: "PENDING",
    notes: input.notes,
    doctorComments: "",
  };
  await appointments.insertOne(doc);
  const appointment = toAppointment(doc);
  after(() => notify(appointment));
  return NextResponse.json(appointment);
});
