// Creates the roles and indexes the app needs. Safe to run again, and on an existing database.
import { ObjectId } from "mongodb";
import { collections, mongoClient } from "../src/db";
import { ROLES } from "../src/lib/types";

async function main() {
  const { appointments, doctors, patients, roles, users } = collections();
  for (const name of ROLES) {
    await roles.updateOne({ name }, { $setOnInsert: { _id: new ObjectId(), name } }, { upsert: true });
  }
  await users.createIndex({ username: 1 }, { unique: true });
  await users.createIndex({ email: 1 }, { unique: true });
  await doctors.createIndex({ email: 1 }, { unique: true });
  await patients.createIndex({ email: 1 }, { unique: true });
  await appointments.createIndex({ "doctor._id": 1, appointmentTime: 1 });
  await appointments.createIndex({ "patient._id": 1, appointmentTime: 1 });
  console.log("Database is ready.");
}

main()
  .catch((error) => {
    console.error(error);
    process.exitCode = 1;
  })
  .finally(() => mongoClient().close());
