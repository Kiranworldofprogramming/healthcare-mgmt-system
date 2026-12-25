import { redirect } from "next/navigation";
import Login from "@/components/Login";
import { getSessionUser } from "@/lib/auth";

export default async function LoginPage() {
  if (await getSessionUser()) redirect("/");
  return <Login />;
}
