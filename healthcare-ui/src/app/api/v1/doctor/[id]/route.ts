import { NextResponse } from "next/server";
import { collections } from "@/db";
import { withLoginEmail } from "@/lib/accounts";
import { forbidden, notFound, readBody, withRoles } from "@/lib/api";
import { findDoctor, updateDoctor } from "@/lib/queries";
import { doctorSchema, idSchema } from "@/lib/validation";

type Params = { id: string };

export const GET = withRoles<Params>(
  ["ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_PATIENT"],
  async ({ params }) => {
    const doctor = await findDoctor({ _id: idSchema.parse(params.id) });
    if (!doctor) throw notFound("Doctor");
    return NextResponse.json({ message: "Doctor fetched successfully", data: doctor });
  },
);

// Admins can update any doctor; doctors only themselves.
export const PUT = withRoles<Params>(
  ["ROLE_ADMIN", "ROLE_DOCTOR"],
  async ({ request, params, user }) => {
    const id = idSchema.parse(params.id);
    if (user.role === "ROLE_DOCTOR" && user.profile.id !== id) throw forbidden();
    const input = await readBody(request, doctorSchema);
    if (user.role === "ROLE_DOCTOR" && input.status === "DISABLED") throw forbidden();

    const current = await findDoctor({ _id: id });
    if (!current) throw notFound("Doctor");
    const doctor = await withLoginEmail(
      collections().doctors,
      current.email,
      input.email,
      () => updateDoctor(id, input),
    );
    return NextResponse.json({ message: "Doctor updated successfully", data: doctor });
  },
);

// Marks the doctor as having left, which keeps past appointments intact and blocks sign-in.
export const DELETE = withRoles<Params>(["ROLE_ADMIN"], async ({ params }) => {
  const doctor = await updateDoctor(idSchema.parse(params.id), { status: "DISABLED" });
  if (!doctor) throw notFound("Doctor");
  return NextResponse.json({ message: "Doctor deleted successfully" });
});
