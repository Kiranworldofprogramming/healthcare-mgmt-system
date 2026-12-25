import { NextResponse } from "next/server";
import { readBody, toErrorResponse } from "@/lib/api";
import { createPatient } from "@/lib/accounts";
import { hashPassword } from "@/lib/password";
import { signUpSchema } from "@/lib/validation";

// Public sign-up only ever creates patients. Admins add doctors.
export async function POST(request: Request) {
  try {
    const { username, password, ...patient } = await readBody(request, signUpSchema);
    await createPatient(patient, { username, passwordHash: await hashPassword(password) });
    return NextResponse.json({ message: "User registered successfully!" });
  } catch (error) {
    return toErrorResponse(error);
  }
}
