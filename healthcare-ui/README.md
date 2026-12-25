# Smart Healthcare System

A full-stack Next.js app for managing doctors, patients and appointments. It replaces the React UI and
the Spring Boot services with one project and uses the same MongoDB database.

**Stack:** Next.js (App Router), React, TypeScript, Bootstrap, MongoDB, Nodemailer.

## Run it

Needs Node.js 22.9 or newer and Docker (for MongoDB).

```bash
npm install
npm run setup   # creates .env, starts MongoDB, adds demo data
npm run dev     # http://localhost:3000
```

Sign in as `admin`, `doctor` or `patient` with the `SEED_PASSWORD` value from the generated `.env`.
Patients can also create their own account from the login page.

Without Docker, run `node scripts/create-env.mjs`, set `MONGODB_URI` in `.env` to any MongoDB, then run
`npm run db:init` and `npm run db:seed`.

## Use the Java project's data

Back up its `mongo-data` folder first. Then either:

- **Connect to the running MongoDB.** Keep the Java project's `mongodb` container running, run
  `node scripts/create-env.mjs`, and set `MONGODB_URI` in `.env` to
  `mongodb://root:<its password>@localhost:27017/healthcare?authSource=admin`. Run `npm run db:init`.
- **Move the data here.** Stop the Java containers and copy `mongo-data` into this folder. Run
  `node scripts/create-env.mjs`, put the old root password in both `MONGO_ROOT_PASSWORD` and
  `MONGODB_URI`, then run `npm run setup`.

Existing logins keep working. `db:init` adds indexes that forbid duplicate usernames and emails, and it
stops with an error if the data already has duplicates. Doctors that were added through the old UI have a
record but no login, because the old system did not create one.

## Scripts

| Script                        | What it does                                        |
| ----------------------------- | --------------------------------------------------- |
| `npm run dev`                 | Development server                                  |
| `npm run build` / `npm start` | Production build and server                         |
| `npm run typecheck` / `lint`  | Checks                                              |
| `npm run db:init`             | Create roles and indexes. Safe to run again         |
| `npm run db:seed`             | Add demo data, only if there are no users yet       |

## What replaced each Java service

| Java project                 | Here                                                                |
| ---------------------------- | ------------------------------------------------------------------- |
| `gateway-service`            | `src/lib/api.ts`: sign-in and role checks on every route            |
| `auth-service`               | `src/app/api/auth`, `src/lib/auth.ts`, `src/lib/accounts.ts`        |
| `doctor-service`             | `src/app/api/v1/doctor`                                             |
| `patient-service`            | `src/app/api/v1/patient`                                            |
| `appointment-service`        | `src/app/api/v1/appointments`                                       |
| `notification-service`, Kafka | `src/lib/notifications.ts`, run after the response is sent         |
| `admin-service`              | `GET /api/health`                                                   |
| Bean validation              | `src/lib/validation.ts`                                             |
| MongoDB documents            | `src/db/index.ts`, same collections and fields                      |

## Emails

Set the `MAIL_SERVER_*` values in `.env` to turn them on. The doctor is told about new and cancelled
appointments; the patient is told when one is confirmed, rejected or completed. A failed email is logged
and not retried.

## API

Sign-in sets an HTTP-only cookie that lasts 24 hours. "Own" means the record belongs to the signed-in user.

| Method and path                              | Who can call it                             |
| -------------------------------------------- | ------------------------------------------- |
| `POST /api/auth/signin`                      | Anyone                                      |
| `POST /api/auth/signup`                      | Anyone. Always creates a patient            |
| `POST /api/auth/logout`                      | Anyone                                      |
| `POST /api/v1/doctor`                        | Admin                                       |
| `GET /api/v1/doctor/all`                     | Any signed-in user                          |
| `GET /api/v1/doctor/{id}`                    | Any signed-in user                          |
| `GET /api/v1/doctor/email/{email}`           | Any signed-in user                          |
| `PUT /api/v1/doctor/{id}`                    | Admin, doctor (own)                         |
| `DELETE /api/v1/doctor/{id}`                 | Admin. Marks the doctor as having left      |
| `POST /api/v1/patient`                       | Admin                                       |
| `GET /api/v1/patient/all`                    | Admin                                       |
| `GET /api/v1/patient/email/{email}`          | Admin, patient (own)                        |
| `GET /api/v1/patient/{id}`                   | Admin, patient (own)                        |
| `PATCH /api/v1/patient/{id}`                 | Admin, patient (own)                        |
| `DELETE /api/v1/patient/{id}`                | Admin. Refused if they have appointments    |
| `POST /api/v1/appointments/create`           | Patient, for themselves                     |
| `GET /api/v1/appointments/all`               | Admin                                       |
| `GET /api/v1/appointments/doctor/{id}`       | Admin, doctor (own)                         |
| `GET /api/v1/appointments/patient/{id}`      | Admin, patient (own)                        |
| `PUT /api/v1/appointments`                   | Admin, doctor (own), patient (own, cancel)  |
| `DELETE /api/v1/appointments/{id}`           | Admin                                       |
| `GET /api/health`                            | Anyone                                      |

## Deploying

- Set `AUTH_SECRET` (32+ random characters) and `MONGODB_URI` on the host, then run `npm run db:init`.
- Serve over HTTPS. In production the session cookie is HTTPS-only, so sign-in does not work over plain
  HTTP except on `localhost`.
- Do not carry the Java project's sample accounts into production. Their passwords are in its source code.
- There is no sign-in rate limit, email verification or password change yet. Add them before real use.

To run the app in Docker as well: `docker compose --profile app up --build`.
