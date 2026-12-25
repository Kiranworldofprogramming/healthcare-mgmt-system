import { MongoClient, type DBRef, type ObjectId } from "mongodb";
import type { AppointmentStatus, DoctorStatus, Role } from "../lib/types";

// The documents below match what the Spring Boot services store, so this app and an
// existing `healthcare` database work together without a migration.

export interface RoleDoc {
  _id: ObjectId;
  name: Role;
}

export interface UserDoc {
  _id: ObjectId;
  username: string;
  /** Links the account to its doctor or patient record. */
  email: string;
  /** BCrypt hash. */
  password: string;
  roles: DBRef[];
}

export interface DoctorDoc {
  _id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  speciality: string;
  yearsOfExperience: number;
  status: DoctorStatus;
}

export interface PatientDoc {
  _id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  age: number;
}

export interface AppointmentDoc {
  _id: string;
  /** Copies of the records. They are refreshed whenever the doctor or patient changes. */
  patient: PatientDoc;
  doctor: DoctorDoc;
  /** Local clinic time stored as if it were UTC, as the Java service did. */
  appointmentTime: Date;
  status: AppointmentStatus;
  notes: string;
  doctorComments: string | null;
}

// Reuse one client across hot reloads in development.
const globalForMongo = globalThis as unknown as { mongoClient?: MongoClient };

export function mongoClient() {
  const uri = process.env.MONGODB_URI;
  if (!uri) throw new Error("MONGODB_URI is not set. Run `npm run setup`.");
  globalForMongo.mongoClient ??= new MongoClient(uri, {
    serverSelectionTimeoutMS: 4000,
    ignoreUndefined: true,
  });
  return globalForMongo.mongoClient;
}

/** The app's collections, in the database that MONGODB_URI names. */
export function collections() {
  const db = mongoClient().db();
  return {
    roles: db.collection<RoleDoc>("roles"),
    users: db.collection<UserDoc>("users"),
    doctors: db.collection<DoctorDoc>("doctors"),
    patients: db.collection<PatientDoc>("patients"),
    appointments: db.collection<AppointmentDoc>("appointments"),
  };
}
