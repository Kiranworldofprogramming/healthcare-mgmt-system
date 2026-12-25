import { after, NextResponse } from "next/server";
import { collections } from "@/db";
import { ApiError, forbidden, notFound, readBody, withRoles } from "@/lib/api";
import { notify } from "@/lib/notifications";
import { toAppointment } from "@/lib/queries";
import type { AppointmentStatus, Role } from "@/lib/types";
import { updateAppointmentSchema } from "@/lib/validation";

// Which status each role can move an appointment to, by its current status.
const TRANSITIONS: Record<Role, Partial<Record<AppointmentStatus, AppointmentStatus[]>>> = {
  ROLE_PATIENT: { PENDING: ["REJECTED"], CONFIRMED: ["REJECTED"] },
  ROLE_DOCTOR: { PENDING: ["CONFIRMED", "REJECTED"], CONFIRMED: ["COMPLETED"] },
  ROLE_ADMIN: {
    PENDING: ["CONFIRMED", "REJECTED"],
    CONFIRMED: ["COMPLETED", "REJECTED"],
  },
};

// Only the status and the doctor's comments can change after booking.
export const PUT = withRoles(
  ["ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_PATIENT"],
  async ({ request, user }) => {
    const input = await readBody(request, updateAppointmentSchema);
    const { appointments } = collections();
    const current = await appointments.findOne({ _id: input.id });
    if (!current) throw notFound("Appointment");
    if (user.role === "ROLE_PATIENT" && current.patient._id !== user.profile.id) throw forbidden();
    if (user.role === "ROLE_DOCTOR" && current.doctor._id !== user.profile.id) throw forbidden();

    if (!TRANSITIONS[user.role][current.status]?.includes(input.status)) {
      throw new ApiError(409, `Cannot change ${current.status} to ${input.status}`);
    }

    // Matching on the old status stops two people changing it at the same time.
    const isPatient = user.role === "ROLE_PATIENT";
    const updated = await appointments.findOneAndUpdate(
      { _id: current._id, status: current.status },
      {
        $set: {
          status: input.status,
          doctorComments: (isPatient ? undefined : input.doctorComments) ?? current.doctorComments,
        },
      },
      { returnDocument: "after" },
    );
    if (!updated) throw new ApiError(409, "This appointment was just changed");

    const appointment = toAppointment(updated);
    after(() => notify(appointment, { cancelledByPatient: isPatient }));
    return NextResponse.json(appointment);
  },
);
