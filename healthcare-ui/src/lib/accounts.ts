import { randomUUID } from "node:crypto";
import { DBRef, MongoServerError, ObjectId, type Collection } from "mongodb";
import { collections, type DoctorDoc, type PatientDoc, type UserDoc } from "../db";
import type { Role } from "./types";

export const isDuplicateKey = (error: unknown) =>
  error instanceof MongoServerError && error.code === 11000;

/** Thrown when a username or email belongs to someone else. */
export class TakenError extends Error {}

// A login finds its record by email, and emails are not verified. So a login must never be
// given the email of a record that already exists, or it would open someone else's record.
async function assertEmailFree(
  records: Collection<DoctorDoc> | Collection<PatientDoc>,
  email: string,
) {
  if (await (records as Collection<DoctorDoc | PatientDoc>).findOne({ email })) {
    throw new TakenError("That email is already in use");
  }
}

interface Login {
  username: string;
  passwordHash: string;
}

async function createUser(role: Role, email: string, login: Login) {
  const { roles, users } = collections();
  const roleDoc = await roles.findOne({ name: role });
  if (!roleDoc) throw new Error(`${role} is missing. Run \`npm run db:init\`.`);
  const user: UserDoc = {
    _id: new ObjectId(),
    username: login.username,
    email,
    password: login.passwordHash,
    roles: [new DBRef("roles", roleDoc._id)],
  };
  try {
    await users.insertOne(user);
  } catch (error) {
    if (isDuplicateKey(error)) throw new TakenError("That username or email is already in use");
    throw error;
  }
  return user._id;
}

/**
 * Creates the login first, because its unique indexes settle who gets the name, then the
 * record. A standalone MongoDB has no transactions, so a failed record removes the login.
 */
async function createWithLogin(
  role: Role,
  email: string,
  login: Login,
  records: Collection<DoctorDoc> | Collection<PatientDoc>,
  insertRecord: () => Promise<unknown>,
) {
  await assertEmailFree(records, email);
  const userId = await createUser(role, email, login);
  try {
    await insertRecord();
  } catch (error) {
    await collections().users.deleteOne({ _id: userId });
    if (isDuplicateKey(error)) throw new TakenError("That email is already in use");
    throw error;
  }
}

export async function createAdmin(email: string, login: Login) {
  await createUser("ROLE_ADMIN", email, login);
}

export async function createDoctor(fields: Omit<DoctorDoc, "_id">, login: Login) {
  const doctor: DoctorDoc = { _id: randomUUID(), ...fields };
  await createWithLogin("ROLE_DOCTOR", doctor.email, login, collections().doctors, () =>
    collections().doctors.insertOne(doctor),
  );
  return doctor;
}

export async function createPatient(fields: Omit<PatientDoc, "_id">, login: Login) {
  const patient: PatientDoc = { _id: randomUUID(), ...fields };
  await createWithLogin("ROLE_PATIENT", patient.email, login, collections().patients, () =>
    collections().patients.insertOne(patient),
  );
  return patient;
}

/** Runs `save`, moving the login to the new email first so the two stay linked. */
export async function withLoginEmail<T>(
  records: Collection<DoctorDoc> | Collection<PatientDoc>,
  oldEmail: string,
  newEmail: string,
  save: () => Promise<T>,
) {
  if (oldEmail === newEmail) return save();
  await assertEmailFree(records, newEmail);
  const { users } = collections();
  const taken = () => new TakenError("That email is already in use");
  try {
    await users.updateOne({ email: oldEmail }, { $set: { email: newEmail } });
  } catch (error) {
    throw isDuplicateKey(error) ? taken() : error;
  }
  try {
    return await save();
  } catch (error) {
    await users.updateOne({ email: newEmail }, { $set: { email: oldEmail } });
    throw isDuplicateKey(error) ? taken() : error;
  }
}
