import AddDoctor from "@/components/AddDoctor";
import { requirePageRole } from "@/lib/auth";

export default async function NewDoctorPage() {
  await requirePageRole("ROLE_ADMIN");
  return <AddDoctor />;
}
