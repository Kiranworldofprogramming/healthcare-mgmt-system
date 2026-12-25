import { NextResponse } from "next/server";
import { withRoles } from "@/lib/api";
import { listPatients } from "@/lib/queries";

export const GET = withRoles(["ROLE_ADMIN"], async () =>
  NextResponse.json({ message: "Fetched patients successfully", data: await listPatients() }),
);
