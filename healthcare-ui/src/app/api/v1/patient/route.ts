import { NextResponse } from "next/server";
import { createPatient } from "@/lib/accounts";
import { readBody, withRoles } from "@/lib/api";
import { generatePassword, hashPassword } from "@/lib/password";
import { toPatient } from "@/lib/queries";
import { patientSchema } from "@/lib/validation";

// Creates the patient and their login. The temporary password is returned only here.
export const POST = withRoles(["ROLE_ADMIN"], async ({ request }) => {
  const input = await readBody(request, patientSchema);
  const temporaryPassword = generatePassword();
  const patient = await createPatient(input, {
    username: input.email,
    passwordHash: await hashPassword(temporaryPassword),
  });
  return NextResponse.json({
    message: "Patient saved successfully",
    data: toPatient(patient),
    login: { username: input.email, temporaryPassword },
  });
});
