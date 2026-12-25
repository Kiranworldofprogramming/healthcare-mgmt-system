import "server-only";
import nodemailer from "nodemailer";
import type { Appointment } from "./types";
import { fullName } from "./format";

// Takes the place of the Kafka topic and the notification service. Call it inside `after()`,
// so the email goes out once the response has been sent and cannot delay or fail the request.

const timeFormat = new Intl.DateTimeFormat("en-GB", {
  day: "2-digit",
  month: "long",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hour12: true,
  timeZone: "UTC", // The time is already clinic time, so do not shift it.
});

function compose(appointment: Appointment, cancelledByPatient: boolean) {
  const { patient, doctor, notes, doctorComments } = appointment;
  const doctorName = `Dr. ${fullName(doctor)}`;
  const details = [
    `Date and time: ${timeFormat.format(new Date(`${appointment.appointmentTime}Z`))}`,
    `Notes: ${notes || "N/A"}`,
    `Doctor's comments: ${doctorComments || "N/A"}`,
  ].join("\n");
  const letter = (name: string, opening: string) =>
    `Dear ${name},\n\n${opening}\n\n${details}\n\nThank you,\nSmart Healthcare System`;
  const toPatient = (subject: string, opening: string) => ({
    to: patient.email,
    subject,
    text: letter(fullName(patient), opening),
  });
  const toDoctor = (subject: string, opening: string) => ({
    to: doctor.email,
    subject,
    text: letter(doctorName, opening),
  });

  switch (appointment.status) {
    case "PENDING":
      return toDoctor(
        "Appointment Pending Approval",
        `${fullName(patient)} has requested an appointment with you. Please confirm or reject it.`,
      );
    case "CONFIRMED":
      return toPatient(
        "Appointment Confirmed",
        `Your appointment with ${doctorName} has been confirmed.`,
      );
    case "COMPLETED":
      return toPatient(
        "Appointment Completed",
        `Your appointment with ${doctorName} has been completed.`,
      );
    case "REJECTED":
      return cancelledByPatient
        ? toDoctor(
            "Appointment Cancelled",
            `${fullName(patient)} has cancelled their appointment with you.`,
          )
        : toPatient(
            "Appointment Rejected",
            `We are sorry, but ${doctorName} cannot take your appointment. Please book another time or doctor.`,
          );
  }
}

/** Emails whoever needs to know about a new or changed appointment. Never throws. */
export async function notify(appointment: Appointment, { cancelledByPatient = false } = {}) {
  const { MAIL_SERVER_HOST, MAIL_SERVER_PORT, MAIL_SERVER_USERNAME, MAIL_SERVER_PASSWORD } =
    process.env;
  if (!MAIL_SERVER_HOST) return;
  try {
    const port = Number(MAIL_SERVER_PORT || 587);
    const transport = nodemailer.createTransport({
      host: MAIL_SERVER_HOST,
      port,
      secure: port === 465,
      requireTLS: Boolean(MAIL_SERVER_PASSWORD) && port !== 465,
      auth: MAIL_SERVER_PASSWORD
        ? { user: MAIL_SERVER_USERNAME, pass: MAIL_SERVER_PASSWORD }
        : undefined,
    });
    await transport.sendMail({
      from: MAIL_SERVER_USERNAME,
      ...compose(appointment, cancelledByPatient),
    });
  } catch (error) {
    console.error(`Could not send the email for appointment ${appointment.id}`, error);
  }
}
