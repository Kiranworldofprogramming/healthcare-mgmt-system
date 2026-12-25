import { NextResponse } from "next/server";
import { forbidden, withRoles } from "@/lib/api";
import { listAppointments } from "@/lib/queries";
import { idSchema } from "@/lib/validation";

export const GET = withRoles<{ patientId: string }>(
  ["ROLE_ADMIN", "ROLE_PATIENT"],
  async ({ params, user }) => {
    const patientId = idSchema.parse(params.patientId);
    if (user.role === "ROLE_PATIENT" && user.profile.id !== patientId) throw forbidden();
    return NextResponse.json(await listAppointments({ "patient._id": patientId }));
  },
);
