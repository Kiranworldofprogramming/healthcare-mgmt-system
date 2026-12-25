import { NextResponse } from "next/server";
import { collections } from "@/db";
import { ApiError, readBody, toErrorResponse } from "@/lib/api";
import { createSession, loadSessionUser } from "@/lib/auth";
import { verifyPassword } from "@/lib/password";
import { signInSchema } from "@/lib/validation";

export async function POST(request: Request) {
  try {
    const { username, password } = await readBody(request, signInSchema);
    const account = await collections().users.findOne({ username });
    const valid = await verifyPassword(password, account?.password);
    if (!valid || !account) throw new ApiError(401, "Incorrect username or password");

    const user = await loadSessionUser(account._id.toHexString());
    if (!user) throw new ApiError(403, "This account is not active. Contact an administrator.");

    await createSession(user.id);
    return NextResponse.json(user);
  } catch (error) {
    return toErrorResponse(error);
  }
}
