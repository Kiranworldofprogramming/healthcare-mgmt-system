import { NextResponse } from "next/server";
import { withRoles } from "@/lib/api";
import { listDoctors } from "@/lib/queries";

// Patients need this list to book an appointment.
export const GET = withRoles(["ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_PATIENT"], async () =>
  NextResponse.json({ message: "Fetched doctors successfully", data: await listDoctors() }),
);
