import { NextResponse } from "next/server";
import { readBody, withRoles } from "@/lib/api";
import { createDoctor } from "@/lib/accounts";
import { generatePassword, hashPassword } from "@/lib/password";
import { toDoctor } from "@/lib/queries";
import { doctorSchema } from "@/lib/validation";

// Creates the doctor and their login. The temporary password is returned only here.
export const POST = withRoles(["ROLE_ADMIN"], async ({ request }) => {
  const input = await readBody(request, doctorSchema);
  const temporaryPassword = generatePassword();
  const doctor = await createDoctor(input, {
    username: input.email,
    passwordHash: await hashPassword(temporaryPassword),
  });
  return NextResponse.json({
    message: "Doctor saved successfully",
    data: toDoctor(doctor),
    login: { username: input.email, temporaryPassword },
  });
});
