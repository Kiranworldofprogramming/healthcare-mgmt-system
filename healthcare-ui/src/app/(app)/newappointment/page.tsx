import AddAppointment from "@/components/AddAppointment";
import { requirePageRole } from "@/lib/auth";

export default async function NewAppointmentPage() {
  await requirePageRole("ROLE_PATIENT");
  return <AddAppointment />;
}
