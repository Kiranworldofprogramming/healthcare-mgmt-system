import Navbar from "@/components/Navbar";
import { requirePageRole } from "@/lib/auth";
import { ROLES } from "@/lib/types";

export default async function AppLayout({ children }: { children: React.ReactNode }) {
  const user = await requirePageRole(...ROLES);
  return (
    <>
      <Navbar user={user} />
      {children}
    </>
  );
}
