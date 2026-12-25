// Adds demo users and appointments to a database that has no users yet.
import { randomUUID } from "node:crypto";
import { collections, mongoClient } from "../src/db";
import { createAdmin, createDoctor, createPatient } from "../src/lib/accounts";
import { hashPassword } from "../src/lib/password";

/** A clinic time, stored as if it were UTC. */
function clinicTime(daysFromNow: number, time: string) {
  const day = new Date(Date.now() + daysFromNow * 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
  return new Date(`${day}T${time}Z`);
}

async function main() {
  const { appointments, users } = collections();
  if (await users.findOne()) {
    console.log("Database already has users, so no demo data was added.");
    return;
  }
  const password = process.env.SEED_PASSWORD;
  if (!password) throw new Error("Set SEED_PASSWORD in .env.");
  const passwordHash = await hashPassword(password);
  const login = (username: string) => ({ username, passwordHash });

  await createAdmin("admin@example.com", login("admin"));
  const asha = await createDoctor(
    { firstName: "Asha", lastName: "Menon", email: "asha.menon@example.com", phone: "555-0101", speciality: "Cardiology", yearsOfExperience: 12, status: "AVAILABLE" },
    login("doctor"),
  );
  await createDoctor(
    { firstName: "Daniel", lastName: "Reyes", email: "daniel.reyes@example.com", phone: "555-0102", speciality: "Dermatology", yearsOfExperience: 7, status: "NOT_AVAILABLE" },
    login("daniel.reyes"),
  );
  const mei = await createDoctor(
    { firstName: "Mei", lastName: "Tanaka", email: "mei.tanaka@example.com", phone: "555-0103", speciality: "Pediatrics", yearsOfExperience: 4, status: "AVAILABLE" },
    login("mei.tanaka"),
  );
  const ravi = await createPatient(
    { firstName: "Ravi", lastName: "Iyer", email: "ravi.iyer@example.com", phone: "555-0201", age: 34 },
    login("patient"),
  );
  const lena = await createPatient(
    { firstName: "Lena", lastName: "Fischer", email: "lena.fischer@example.com", phone: "555-0202", age: 58 },
    login("lena.fischer"),
  );

  await appointments.insertMany([
    { _id: randomUUID(), patient: ravi, doctor: asha, appointmentTime: clinicTime(2, "10:30"), status: "PENDING", notes: "Follow-up on blood pressure readings", doctorComments: "" },
    { _id: randomUUID(), patient: lena, doctor: asha, appointmentTime: clinicTime(3, "14:00"), status: "CONFIRMED", notes: "Annual heart check", doctorComments: "" },
    { _id: randomUUID(), patient: ravi, doctor: mei, appointmentTime: clinicTime(-5, "09:15"), status: "COMPLETED", notes: "Vaccination advice for my daughter", doctorComments: "Schedule shared, no concerns." },
  ]);

  console.log("Added demo data. Sign in as admin, doctor or patient with SEED_PASSWORD from .env.");
}

main()
  .catch((error) => {
    console.error(error);
    process.exitCode = 1;
  })
  .finally(() => mongoClient().close());
