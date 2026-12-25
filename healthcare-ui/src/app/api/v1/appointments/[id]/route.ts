import { NextResponse } from "next/server";
import { collections } from "@/db";
import { notFound, withRoles } from "@/lib/api";
import { idSchema } from "@/lib/validation";

export const DELETE = withRoles<{ id: string }>(["ROLE_ADMIN"], async ({ params }) => {
  const { deletedCount } = await collections().appointments.deleteOne({
    _id: idSchema.parse(params.id),
  });
  if (deletedCount === 0) throw notFound("Appointment");
  return NextResponse.json({ message: "Appointment deleted successfully" });
});
