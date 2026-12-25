import { randomBytes } from "node:crypto";
import bcrypt from "bcryptjs";

const ROUNDS = 10; // Same cost as the Java service.

export const hashPassword = (password: string) => bcrypt.hash(password, ROUNDS);

// Compared against when the username is unknown, so both cases take the same time.
const placeholderHash = hashPassword(randomBytes(16).toString("hex"));

export async function verifyPassword(password: string, hash: string | undefined) {
  const matches = await bcrypt.compare(password, hash ?? (await placeholderHash));
  return hash !== undefined && matches;
}

/** A random password that meets the sign-up rules. */
export const generatePassword = () => `Tmp#1${randomBytes(8).toString("hex")}`;
