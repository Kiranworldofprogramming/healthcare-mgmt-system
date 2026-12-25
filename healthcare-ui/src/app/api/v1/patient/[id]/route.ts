import { NextResponse } from "next/server";
import { collections } from "@/db";
import { withLoginEmail } from "@/lib/accounts";
import { ApiError, forbidden, notFound, readBody, withRoles } from "@/lib/api";
import { findPatient, updatePatient } from "@/lib/queries";
import { idSchema, patientSchema } from "@/lib/validation";

type Params = { id: string };

// Admins can read and update any patient; patients only themselves.
export const GET = withRoles<Params>(
  ["ROLE_ADMIN", "ROLE_PATIENT"],
  async ({ params, user }) => {
    const id = idSchema.parse(params.id);
    if (user.role === "ROLE_PATIENT" && user.profile.id !== id) throw forbidden();
    const patient = await findPatient({ _id: id });
    if (!patient) throw notFound("Patient");
    return NextResponse.json({ message: "Patient fetched successfully", data: patient });
  },
);

export const PATCH = withRoles<Params>(
  ["ROLE_ADMIN", "ROLE_PATIENT"],
  async ({ request, params, user }) => {
    const id = idSchema.parse(params.id);
    if (user.role === "ROLE_PATIENT" && user.profile.id !== id) throw forbidden();
    const input = await readBody(request, patientSchema);

    const current = await findPatient({ _id: id });
    if (!current) throw notFound("Patient");
    const patient = await withLoginEmail(
      collections().patients,
      current.email,
      input.email,
      () => updatePatient(id, input),
    );
    return NextResponse.json({ message: "Patient updated successfully", data: patient });
  },
);

// Removes the patient and their login. Refused while appointments still refer to them.
export const DELETE = withRoles<Params>(["ROLE_ADMIN"], async ({ params }) => {
  const id = idSchema.parse(params.id);
  const { appointments, patients, users } = collections();
  if (await appointments.findOne({ "patient._id": id })) {
    throw new ApiError(409, "This patient has appointments and cannot be deleted");
  }
  const deleted = await patients.findOneAndDelete({ _id: id });
  if (!deleted) throw notFound("Patient");
  await users.deleteOne({ email: deleted.email });
  return NextResponse.json({ message: "Patient deleted successfully" });
});
