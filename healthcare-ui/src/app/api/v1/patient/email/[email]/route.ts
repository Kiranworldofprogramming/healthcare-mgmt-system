import { NextResponse } from "next/server";
import { forbidden, notFound, withRoles } from "@/lib/api";
import { findPatient } from "@/lib/queries";
import { emailLookupSchema } from "@/lib/validation";

// Patients can only look themselves up.
export const GET = withRoles<{ email: string }>(
  ["ROLE_ADMIN", "ROLE_PATIENT"],
  async ({ params, user }) => {
    const email = emailLookupSchema.parse(decodeURIComponent(params.email));
    if (user.role === "ROLE_PATIENT" && user.profile.email !== email) throw forbidden();
    const patient = await findPatient({ email });
    if (!patient) throw notFound("Patient");
    return NextResponse.json({ message: "Patient fetched successfully", data: patient });
  },
);
