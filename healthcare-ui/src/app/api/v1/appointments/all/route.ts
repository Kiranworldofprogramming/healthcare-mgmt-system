import { NextResponse } from "next/server";
import { withRoles } from "@/lib/api";
import { listAppointments } from "@/lib/queries";

export const GET = withRoles(["ROLE_ADMIN"], async () =>
  NextResponse.json(await listAppointments()),
);
