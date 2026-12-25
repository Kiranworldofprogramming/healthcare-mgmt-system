import "server-only";
import { cache } from "react";
import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { jwtVerify, SignJWT } from "jose";
import { ObjectId } from "mongodb";
import { collections } from "@/db";
import { findDoctor, findPatient } from "./queries";
import type { Role, SessionUser } from "./types";

const COOKIE = "session";
const MAX_AGE_SECONDS = 60 * 60 * 24;

function secret() {
  const value = process.env.AUTH_SECRET;
  if (!value || value.length < 32) {
    throw new Error("AUTH_SECRET must be set to at least 32 characters. Run `npm run setup`.");
  }
  return new TextEncoder().encode(value);
}

export async function createSession(userId: string) {
  const token = await new SignJWT()
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(userId)
    .setIssuedAt()
    .setExpirationTime(`${MAX_AGE_SECONDS}s`)
    .sign(secret());

  (await cookies()).set(COOKIE, token, {
    httpOnly: true,
    sameSite: "lax",
    secure: process.env.NODE_ENV === "production",
    path: "/",
    maxAge: MAX_AGE_SECONDS,
  });
}

export async function deleteSession() {
  (await cookies()).delete(COOKIE);
}

/** Loads the role and profile for a user. Returns null if the account cannot be used. */
export async function loadSessionUser(userId: string): Promise<SessionUser | null> {
  if (!ObjectId.isValid(userId)) return null;
  const { roles, users } = collections();
  const user = await users.findOne({ _id: new ObjectId(userId) });
  const roleId = user?.roles[0]?.oid;
  const role = roleId && (await roles.findOne({ _id: roleId }))?.name;
  if (!user || !role) return null;
  const { username, email } = user;

  if (role === "ROLE_DOCTOR") {
    const profile = await findDoctor({ email });
    return profile && profile.status !== "DISABLED"
      ? { id: userId, username, role, profile }
      : null;
  }
  if (role === "ROLE_PATIENT") {
    const profile = await findPatient({ email });
    return profile ? { id: userId, username, role, profile } : null;
  }
  return { id: userId, username, role, profile: null };
}

/**
 * The signed-in user, or null. The role is read from the database rather than the
 * token, so removing a doctor ends their access at once. Cached per request.
 */
export const getSessionUser = cache(async (): Promise<SessionUser | null> => {
  const token = (await cookies()).get(COOKIE)?.value;
  if (!token) return null;
  const key = secret();

  let userId: string;
  try {
    const { payload } = await jwtVerify(token, key, { algorithms: ["HS256"] });
    userId = payload.sub ?? "";
  } catch {
    return null; // Expired or tampered with.
  }
  return loadSessionUser(userId);
});

/** Page guard: the server-side replacement for the old <ProtectedRoute>. */
export async function requirePageRole(...roles: Role[]): Promise<SessionUser> {
  const user = await getSessionUser();
  if (!user) redirect("/login");
  if (!roles.includes(user.role)) redirect("/unauthorized");
  return user;
}
