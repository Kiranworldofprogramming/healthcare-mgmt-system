import { NextResponse } from "next/server";
import { notFound, withRoles } from "@/lib/api";
import { findDoctor } from "@/lib/queries";
import { emailLookupSchema } from "@/lib/validation";

export const GET = withRoles<{ email: string }>(
  ["ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_PATIENT"],
  async ({ params }) => {
    const doctor = await findDoctor({ email: emailLookupSchema.parse(decodeURIComponent(params.email)) });
    if (!doctor) throw notFound("Doctor");
    return NextResponse.json({ message: "Doctor fetched successfully", data: doctor });
  },
);
