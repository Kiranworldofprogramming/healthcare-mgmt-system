import Home from "@/components/Home";
import { requirePageRole } from "@/lib/auth";
import { ROLES } from "@/lib/types";

export default async function HomePage() {
  return <Home user={await requirePageRole(...ROLES)} />;
}
