// These match what the Spring Boot services send.

export type DoctorStatus = "AVAILABLE" | "NOT_AVAILABLE" | "DISABLED";
export type AppointmentStatus = "PENDING" | "CONFIRMED" | "COMPLETED" | "REJECTED";

interface Person {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
}

export interface Doctor extends Person {
  speciality: string;
  yearsOfExperience: number;
  status: DoctorStatus;
}

export interface Patient extends Person {
  age: number;
}

export interface Appointment {
  id: string;
  /** Clinic time without a zone, such as "2026-12-19T11:00". */
  appointmentTime: string;
  status: AppointmentStatus;
  notes: string;
  doctorComments: string;
  patient: Patient;
  doctor: Doctor;
}

/** What auth-service returns when someone signs in. */
export interface Account {
  token: string;
  id: string;
  username: string;
  email: string;
  roles: string[];
}

interface Session {
  username: string;
  email: string;
  token: string;
  /** When the token stops working, in milliseconds. */
  expiresAt: number;
}

export type User = Session &
  (
    | { role: "ROLE_ADMIN"; profile: null }
    | { role: "ROLE_DOCTOR"; profile: Doctor }
    | { role: "ROLE_PATIENT"; profile: Patient }
  );

/** The result of creating a login for a new doctor or patient. */
export type NewLogin =
  | { username: string; temporaryPassword: string }
  | { problem: string };

export type PaymentMethod = "CARD" | "UPI" | "CASH";
export type OnlineMethod = Exclude<PaymentMethod, "CASH">;

export interface Bill {
  id: string;
  /** A bill is for an appointment or for medicines, so one of these is null. */
  appointmentId: string | null;
  saleId: string | null;
  appointmentTime: string | null;
  patientName: string;
  doctorName: string | null;
  description: string;
  /** In paise, so 50000 is 500 rupees. */
  amount: number;
  currency: string;
  status: "PENDING" | "PAID" | "CANCELLED";
  method: PaymentMethod | null;
  receiptNumber: string | null;
  /** The online payment's id, for card and UPI. */
  reference: string | null;
  /** Money arrived online after the bill was paid in cash or cancelled. */
  refundDue: boolean;
  /** Simulated, so no money moved. */
  test: boolean;
  createdAt: string;
  paidAt: string | null;
}

/** What payment-service returns to open a card or UPI payment. */
export interface Checkout {
  mode: "demo" | "razorpay";
  publicKey: string | null;
  orderId: string | null;
  bill: Bill;
}

export type MedicineForm =
  | "TABLET"
  | "CAPSULE"
  | "SYRUP"
  | "INJECTION"
  | "CREAM"
  | "DROPS"
  | "INHALER"
  | "OTHER";

export interface Batch {
  id: string;
  number: string;
  /** The last month in which it may be used, such as "2027-06". */
  expiry: string;
  mrp: number;
  quantity: number;
}

export interface Medicine {
  id: string;
  name: string;
  genericName: string;
  strength: string;
  form: MedicineForm;
  /** Units in one pack, such as 10 for a strip of 10 tablets. */
  packSize: number;
  manufacturer: string;
  prescriptionOnly: boolean;
  reorderLevel: number;
  /** False once the pharmacy stops selling it. Only admins see these. */
  active: boolean;
  /** Units that can be sold now. */
  available: number;
  /** The price of a pack in paise, or null if there is no stock. */
  mrp: number | null;
  /** Only sent to admins. */
  batches: Batch[] | null;
}

export interface Prescription {
  id: string;
  appointmentId: string;
  patientName: string;
  doctorName: string;
  items: {
    medicineId: string;
    medicine: string;
    genericName: string;
    directions: string;
    days: number;
    quantity: number;
    /** Units that were already sold or set aside. */
    supplied: number;
    substituteAllowed: boolean;
  }[];
  advice: string;
  cancelled: boolean;
  createdAt: string;
}

/** Medicines that were set aside for a patient. */
export interface Sale {
  id: string;
  prescriptionId: string | null;
  patientName: string;
  doctorName: string | null;
  lines: {
    medicineId: string;
    medicine: string;
    quantity: number;
    amount: number;
    portions: { batchNumber: string; expiry: string; mrp: number; quantity: number }[];
  }[];
  total: number;
  status: "RESERVED" | "HANDED_OVER" | "CANCELLED";
  createdAt: string;
  handedOverAt: string | null;
  /** Only set on a new sale. False if its bill could not be created. */
  billed: boolean | null;
}

/** A file format that data-service can read and write. */
export interface SampleFormat {
  id: string;
  label: string;
  extension: string;
}

/** A kind of file that data-service can load. */
export interface DataFile {
  name: string;
  about: string;
  columns: { name: string; required: boolean; help: string }[];
}

export interface DataResult {
  /** With the name of the table, if the file has several. */
  fileName: string;
  /** Null if the file could not be recognised. */
  kind: string | null;
  /** Files after one that failed are not tried. */
  outcome: "LOADED" | "FAILED" | "NOT_TRIED";
  added: number;
  /** Records that were already there. */
  skipped: number;
  problems: string[];
}

/** The result of one eval. */
export interface Check {
  name: string;
  passed: boolean;
  detail: string | null;
}

/** A document that the hospital guide can answer from. */
export interface GuideDocument {
  id: string;
  title: string;
  audience: "EVERYONE" | "STAFF";
  /** Nothing of a refused document is stored. */
  status: "CHECKING" | "READY" | "REFUSED";
  parts: number;
  checks: Check[];
  uploadedAt: string;
}

export interface GuideAnswer {
  /** False if nothing reliable was found. The text then says so. */
  answered: boolean;
  text: string;
  sources: { title: string; page: number }[];
  checks: Check[];
}

export interface Evals {
  running: boolean;
  /** Questions without a document must not be answered. */
  cases: { id: string; question: string; sourceId: string | null; expectedText: string | null }[];
  report: {
    finishedAt: string;
    passed: boolean;
    scores: Check[];
    cases: { question: string; passed: boolean; answer: string; checks: Check[] }[];
  } | null;
}

export interface ChatMessage {
  role: "user" | "assistant";
  content: string;
}

/** Something the assistant prepared. It is saved only when the person confirms it. */
export type Proposal =
  | { kind: "doctor"; doctor: Omit<Doctor, "id"> }
  | {
      kind: "appointment";
      patientId: string;
      patientName: string;
      doctorId: string;
      doctorName: string;
      speciality: string;
      appointmentTime: string;
      notes: string;
    };

/** What the assistant read in a report or prescription. Empty text means "not in the document". */
export interface DocumentAnalysis {
  kind: "REPORT" | "PRESCRIPTION" | "OTHER";
  summary: string;
  findings: {
    name: string;
    value: string;
    referenceRange: string;
    flag: "LOW" | "NORMAL" | "HIGH" | "ABNORMAL" | "NOT_STATED";
    meaning: string;
  }[];
  medicines: { name: string; directions: string; purpose: string; hardToRead: boolean }[];
  promptAttention: string;
  unreadable: string[];
  questions: string[];
}
