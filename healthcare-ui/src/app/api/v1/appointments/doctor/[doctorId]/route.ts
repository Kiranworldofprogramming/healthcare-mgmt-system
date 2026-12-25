import { NextResponse } from "next/server";
import { forbidden, withRoles } from "@/lib/api";
import { listAppointments } from "@/lib/queries";
import { idSchema } from "@/lib/validation";

export const GET = withRoles<{ doctorId: string }>(
  ["ROLE_ADMIN", "ROLE_DOCTOR"],
  async ({ params, user }) => {
    const doctorId = idSchema.parse(params.doctorId);
    if (user.role === "ROLE_DOCTOR" && user.profile.id !== doctorId) throw forbidden();
    return NextResponse.json(await listAppointments({ "doctor._id": doctorId }));
  },
);
