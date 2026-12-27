import type {
  Account,
  Appointment,
  AppointmentStatus,
  Bill,
  ChatMessage,
  Checkout,
  DataFile,
  DataResult,
  Doctor,
  DocumentAnalysis,
  Evals,
  GuideAnswer,
  GuideDocument,
  Medicine,
  NewLogin,
  OnlineMethod,
  Patient,
  Prescription,
  Proposal,
  Sale,
  SampleFormat,
  User,
} from "./types";

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

let token: string | null = null;
/** Sets the token sent with every request. */
export const setToken = (next: string | null) => {
  token = next;
};

let onSignedOut = () => {};
/** Registers what to do when the server says the token is no longer valid. */
export const setSignedOutHandler = (handler: () => void) => {
  onSignedOut = handler;
};

const appointmentListeners = new Set<() => void>();
/** Calls the listener after this app adds or changes an appointment. Returns how to stop. */
export const onAppointmentsChanged = (listener: () => void) => {
  appointmentListeners.add(listener);
  return () => {
    appointmentListeners.delete(listener);
  };
};
const appointmentsChanged = () => appointmentListeners.forEach((listener) => listener());

const UNREACHABLE =
  "Cannot reach the server. Check that the Spring Boot services are running, then try again.";

/** Finds the message in an error. Each service formats its errors differently. */
function errorText(body: unknown, status: number): string {
  if (typeof body === "string" && body && !body.startsWith("<")) return body;
  if (Array.isArray(body)) return body.join(". ");
  if (body && typeof body === "object") {
    // The gateway's own error, sent when it cannot reach a service. Its message is technical.
    if (status >= 500 && "error" in body) return UNREACHABLE;
    if ("data" in body && Array.isArray(body.data)) return body.data.join(". ");
    if ("message" in body && typeof body.message === "string") {
      return body.message.replace(/^Error: /, "");
    }
    // auth-service sends { field: problem }; Spring's own errors have a status instead.
    if (!("status" in body)) return Object.values(body).join(" ");
  }
  return status >= 500 ? UNREACHABLE : "Something went wrong. Try again.";
}

async function send(method: string, path: string, body?: unknown): Promise<unknown> {
  const headers: Record<string, string> = {};
  // The browser sets the type of an upload itself.
  const isUpload = body instanceof FormData;
  if (body !== undefined && !isUpload) headers["Content-Type"] = "application/json";
  if (token) headers.Authorization = `Bearer ${token}`;

  let response: Response;
  let text: string;
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: body === undefined || isUpload ? body : JSON.stringify(body),
    });
    text = await response.text();
  } catch {
    throw new ApiError(0, UNREACHABLE);
  }

  let data: unknown = text;
  try {
    data = JSON.parse(text);
  } catch {
    // Some endpoints answer in plain text.
  }
  if (response.ok) return data;

  if (response.status === 401) {
    if (path === "/auth/signin") throw new ApiError(401, "Incorrect username or password");
    onSignedOut();
  }
  throw new ApiError(response.status, errorText(data, response.status));
}

/** Saves a file from the server. A plain link cannot, because it would not send the token. */
async function download(path: string, fileName: string) {
  let response: Response;
  let file: Blob;
  try {
    response = await fetch(`/api${path}`, { headers: { Authorization: `Bearer ${token}` } });
    file = await response.blob();
  } catch {
    throw new ApiError(0, UNREACHABLE);
  }
  if (!response.ok) {
    if (response.status === 401) onSignedOut();
    throw new ApiError(response.status, "The file could not be downloaded. Try again.");
  }
  const url = URL.createObjectURL(file);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}

/** For endpoints that answer in JSON. */
async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const data = await send(method, path, body);
  if (data === null || typeof data !== "object") {
    throw new ApiError(0, typeof data === "string" && data.length < 200 && data ? data : UNREACHABLE);
  }
  return data as T;
}

const unwrap = async <T>(method: string, path: string, body?: unknown) =>
  (await request<{ data: T }>(method, path, body)).data;

/** The service reports a missing record as a server error, so this reads its message. */
async function findByEmail<T>(service: "doctor" | "patient", email: string): Promise<T | null> {
  try {
    return await unwrap<T>("GET", `/v1/${service}/email/${encodeURIComponent(email)}`);
  } catch (e) {
    if (e instanceof ApiError && /not found/i.test(e.message)) return null;
    throw e;
  }
}

export type DoctorInput = Omit<Doctor, "id">;
export type PatientInput = Omit<Patient, "id">;
export type GuideTurn = { fromPerson: boolean; text: string };
export type EvalInput = { question: string; sourceId: string | null; expectedText: string | null };
export type MedicineInput = Omit<Medicine, "id" | "available" | "mrp" | "batches">;
export type StockInput = { number: string; expiry: string; mrp: number; quantity: number };
export type PrescriptionInput = {
  doctorId: string;
  appointmentId: string;
  advice: string;
  items: {
    medicineId: string;
    directions: string;
    days: number;
    quantity: number;
    substituteAllowed: boolean;
  }[];
};
/** Medicines for a prescription, or for a patient without one. */
export type SaleInput = { prescriptionId: string } | { patientId: string };
/** `item` is the line of the prescription, counting from 0. */
export type SaleLine = { medicineId: string; quantity: number; item?: number };

const signUp = (username: string, email: string, password: string, role: "doctor" | "patient") =>
  request<unknown>("POST", "/auth/signup", { username, email, password, roles: [role] });

function randomText(length: number) {
  const letters = "abcdefghjkmnpqrstuvwxyz23456789";
  return Array.from(
    crypto.getRandomValues(new Uint32Array(length)),
    (n) => letters[n % letters.length],
  ).join("");
}

/**
 * Creates a login for a record that was just added. auth-service links the two by email, and
 * limits usernames to 20 characters, so the username is made from the name.
 */
async function createLogin(
  person: Doctor | Patient,
  role: "doctor" | "patient",
): Promise<NewLogin> {
  const base =
    `${person.firstName}.${person.lastName}`
      .toLowerCase()
      .replace(/[^a-z0-9.]/g, "")
      .slice(0, 15) || role;
  const temporaryPassword = `Tmp#1${randomText(14)}`;
  for (const username of [base.padEnd(3, "0"), `${base}${randomText(4)}`]) {
    try {
      await signUp(username, person.email, temporaryPassword, role);
      return { username, temporaryPassword };
    } catch (e) {
      const problem = e instanceof Error ? e.message : "Something went wrong.";
      if (!/username is already taken/i.test(problem)) return { problem };
    }
  }
  return { problem: "No free username was found." };
}

const lowerEmail = <T extends { email: string }>(input: T): T => ({
  ...input,
  email: input.email.toLowerCase(),
});

const normalise = (a: Appointment): Appointment => ({
  ...a,
  appointmentTime: a.appointmentTime.slice(0, 16),
  doctorComments: a.doctorComments ?? "",
});

const appointments = async (path: string) =>
  (await request<Appointment[]>("GET", `/v1/appointments/${path}`)).map(normalise);

export const api = {
  signIn: (username: string, password: string) =>
    request<Account>("POST", "/auth/signin", { username, password }),

  /** Creates a login, then the patient record that goes with it. */
  async registerPatient(input: PatientInput, username: string, password: string) {
    const details = lowerEmail(input);
    // auth-service refuses an email that already has a patient record.
    await signUp(username, details.email, password, "patient");
    // Adding the record needs a login. The page signs in properly afterwards.
    setToken((await api.signIn(username, password)).token);
    try {
      await unwrap<Patient>("POST", "/v1/patient/", details);
    } finally {
      setToken(null);
    }
  },

  doctors: () => unwrap<Doctor[]>("GET", "/v1/doctor/all"),
  doctorByEmail: (email: string) => findByEmail<Doctor>("doctor", email),
  async addDoctor(input: DoctorInput) {
    const details = lowerEmail(input);
    if (await findByEmail<Doctor>("doctor", details.email)) {
      throw new Error("A doctor with this email already exists.");
    }
    const doctor = await unwrap<Doctor>("POST", "/v1/doctor", details);
    return { person: doctor, login: await createLogin(doctor, "doctor") };
  },
  updateDoctor: (id: string, input: DoctorInput) =>
    unwrap<Doctor>("PUT", `/v1/doctor/${id}`, input),
  removeDoctor: (id: string) => request<unknown>("DELETE", `/v1/doctor/${id}`),

  patients: () => unwrap<Patient[]>("GET", "/v1/patient/all"),
  patientByEmail: (email: string) => findByEmail<Patient>("patient", email),
  async addPatient(input: PatientInput) {
    const details = lowerEmail(input);
    if (await findByEmail<Patient>("patient", details.email)) {
      throw new Error("A patient with this email already exists.");
    }
    const patient = await unwrap<Patient>("POST", "/v1/patient/", details);
    return { person: patient, login: await createLogin(patient, "patient") };
  },
  updatePatient: (id: string, input: PatientInput) =>
    unwrap<Patient>("PATCH", `/v1/patient/${id}`, input),
  removePatient: (id: string) => request<unknown>("DELETE", `/v1/patient/${id}`),

  allAppointments: () => appointments("all"),
  doctorAppointments: (id: string) => appointments(`doctor/${id}`),
  patientAppointments: (id: string) => appointments(`patient/${id}`),

  async book(patient: Pick<Patient, "id">, input: { doctorId: string; appointmentTime: string; notes: string }) {
    await send("POST", "/v1/appointments/create", {
      ...input,
      patientId: patient.id,
      status: "PENDING",
      doctorComments: "",
    });
    appointmentsChanged();
  },

  /**
   * Changes the status of an appointment. The service overwrites the whole record without
   * checking, so this first makes sure that no one else has changed it.
   */
  async updateAppointment(shown: Appointment, status: AppointmentStatus, doctorComments?: string) {
    const latest = (await api.patientAppointments(shown.patient.id)).find((a) => a.id === shown.id);
    if (!latest || latest.status !== shown.status) {
      throw new Error("Someone else just changed this appointment. Reload the page to see it.");
    }
    await send("PUT", "/v1/appointments", {
      id: latest.id,
      doctorId: latest.doctor.id,
      patientId: latest.patient.id,
      appointmentTime: latest.appointmentTime,
      notes: latest.notes,
      doctorComments: doctorComments ?? latest.doctorComments,
      status,
    });
    appointmentsChanged();
  },

  chat: (messages: ChatMessage[]) =>
    unwrap<{ text: string; proposals: Proposal[] }>("POST", "/v1/ai/chat", { messages }),
  readDocument(file: File, question: string, language: string) {
    const form = new FormData();
    form.set("file", file);
    form.set("question", question);
    form.set("language", language);
    return unwrap<DocumentAnalysis>("POST", "/v1/ai/documents", form);
  },

  medicines: () => unwrap<Medicine[]>("GET", "/v1/pharmacy/medicines"),
  addMedicine: (input: MedicineInput) => unwrap<Medicine>("POST", "/v1/pharmacy/medicines", input),
  updateMedicine: (id: string, input: MedicineInput) =>
    unwrap<Medicine>("PUT", `/v1/pharmacy/medicines/${id}`, input),
  addStock: (id: string, input: StockInput) =>
    unwrap<Medicine>("POST", `/v1/pharmacy/medicines/${id}/batches`, input),
  removeStock: (id: string, batchId: string, quantity: number) =>
    unwrap<Medicine>("POST", `/v1/pharmacy/medicines/${id}/batches/${batchId}/remove`, { quantity }),

  prescriptions: () => unwrap<Prescription[]>("GET", "/v1/pharmacy/prescriptions"),
  prescribe: (input: PrescriptionInput) =>
    unwrap<Prescription>("POST", "/v1/pharmacy/prescriptions", input),
  cancelPrescription: (id: string) =>
    unwrap<Prescription>("POST", `/v1/pharmacy/prescriptions/${id}/cancel`),

  sales: () => unwrap<Sale[]>("GET", "/v1/pharmacy/sales"),
  sell: (input: SaleInput, lines: SaleLine[]) =>
    unwrap<Sale>("POST", "/v1/pharmacy/sales", { ...input, lines }),
  billSale: (id: string) => unwrap<Sale>("POST", `/v1/pharmacy/sales/${id}/bill`),
  handOverSale: (id: string) => unwrap<Sale>("POST", `/v1/pharmacy/sales/${id}/hand-over`),
  cancelSale: (id: string) => unwrap<Sale>("POST", `/v1/pharmacy/sales/${id}/cancel`),

  askGuide: (question: string, history: GuideTurn[]) =>
    unwrap<GuideAnswer>("POST", "/v1/rag/ask", { question, history }),
  /** Needs no login. Answers only from the documents for everyone. */
  askGuideAsVisitor: (question: string) =>
    unwrap<GuideAnswer>("POST", "/v1/rag/visitors/ask", { question }),
  guideDocuments: () => unwrap<GuideDocument[]>("GET", "/v1/rag/documents"),
  addGuideDocument: (file: File, title: string, audience: string) => {
    const form = new FormData();
    form.set("file", file);
    form.set("title", title);
    form.set("audience", audience);
    return unwrap<GuideDocument>("POST", "/v1/rag/documents", form);
  },
  deleteGuideDocument: (id: string) => unwrap<null>("DELETE", `/v1/rag/documents/${id}`),
  evals: () => unwrap<Evals>("GET", "/v1/rag/evals"),
  addEval: (input: EvalInput) => unwrap<unknown>("POST", "/v1/rag/evals/cases", input),
  deleteEval: (id: string) => unwrap<null>("DELETE", `/v1/rag/evals/cases/${id}`),
  runEvals: () => unwrap<null>("POST", "/v1/rag/evals/run"),

  dataFiles: () => unwrap<DataFile[]>("GET", "/v1/data/files"),
  loadData(files: File[]) {
    const form = new FormData();
    files.forEach((file) => form.append("files", file));
    return unwrap<DataResult[]>("POST", "/v1/data/files", form);
  },
  downloadSample: (name: string, format: SampleFormat) =>
    download(`/v1/data/samples/${name}?format=${format.id}`, `${name}.${format.extension}`),
  downloadSamples: (format: SampleFormat) =>
    download(`/v1/data/samples?format=${format.id}`, "sample-data.zip"),

  bills: () => unwrap<Bill[]>("GET", "/v1/payments"),
  createBill: (
    appointment: Appointment,
    input: { description: string; amount: number },
  ) =>
    unwrap<Bill>("POST", "/v1/payments", {
      ...input,
      appointmentId: appointment.id,
      patientId: appointment.patient.id,
    }),
  recordCash: (id: string) => unwrap<Bill>("POST", `/v1/payments/${id}/cash`),
  cancelBill: (id: string) => unwrap<Bill>("POST", `/v1/payments/${id}/cancel`),
  checkout: (id: string, method: OnlineMethod) =>
    unwrap<Checkout>("POST", `/v1/payments/${id}/checkout`, { method }),
  confirmPayment: (id: string) => unwrap<Bill>("POST", `/v1/payments/${id}/confirm`),
  payDemo: (id: string) => unwrap<Bill>("POST", `/v1/payments/${id}/demo-pay`),
};

/** The appointments this user should see. */
export function appointmentsFor(user: User) {
  if (user.role === "ROLE_DOCTOR") return api.doctorAppointments(user.profile.id);
  if (user.role === "ROLE_PATIENT") return api.patientAppointments(user.profile.id);
  return api.allAppointments();
}
