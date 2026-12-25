import { redirect } from "next/navigation";
import Register from "@/components/Register";
import { getSessionUser } from "@/lib/auth";

export default async function RegisterPage() {
  if (await getSessionUser()) redirect("/");
  return <Register />;
}
