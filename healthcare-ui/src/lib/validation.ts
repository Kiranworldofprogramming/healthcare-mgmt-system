import { z } from "zod";
import { APPOINTMENT_STATUSES, DOCTOR_STATUSES } from "./types";

// Limits follow the validation rules of the Java services.

const text = (max: number) =>
  z
    .string()
    .trim()
    .min(1, "must not be blank")
    .max(max, `must be ${max} characters or less`);

export const idSchema = z.uuid();

export const emailSchema = z
  .string()
  .trim()
  .toLowerCase()
  .max(50, "must be 50 characters or less")
  .pipe(z.email("must be a valid email"));

/** For looking up existing records, which may hold mixed-case addresses. */
export const emailLookupSchema = z.string().trim().pipe(z.email("must be a valid email"));

export const signInSchema = z.object({
  username: z.string().trim().min(1, "must not be blank").max(200),
  password: z.string().min(1, "must not be blank").max(200),
});

export const PASSWORD_PATTERN = /^(?=.*[A-Z])(?=.*[@$!%*?&#])(?=.*\d)[A-Za-z\d@$!%*?&#]{6,40}$/;
export const PASSWORD_HINT =
  "6 to 40 characters, with an uppercase letter, a number and one of @ $ ! % * ? & #";

export const doctorSchema = z.object({
  firstName: text(15),
  lastName: text(15),
  email: emailSchema,
  phone: text(30),
  speciality: text(200),
  yearsOfExperience: z.coerce.number().int().min(0, "must be positive").max(80),
  status: z.enum(DOCTOR_STATUSES),
});

export const patientSchema = z.object({
  firstName: text(15),
  lastName: text(15),
  email: emailSchema,
  phone: text(30),
  age: z.coerce.number().int().min(0, "can't be below 0").max(100, "can't be above 100"),
});

export const signUpSchema = patientSchema.extend({
  username: z
    .string()
    .trim()
    .regex(/^[A-Za-z0-9._-]{3,20}$/, "must be 3 to 20 letters, numbers, dots, dashes or underscores"),
  password: z.string().regex(PASSWORD_PATTERN, `must be ${PASSWORD_HINT}`),
});

export const newAppointmentSchema = z.object({
  doctorId: idSchema,
  appointmentTime: z.iso.datetime({ local: true, offset: false }),
  notes: text(200),
});

export const updateAppointmentSchema = z.object({
  id: idSchema,
  status: z.enum(APPOINTMENT_STATUSES),
  doctorComments: z.string().trim().max(200, "must be 200 characters or less").optional(),
});
