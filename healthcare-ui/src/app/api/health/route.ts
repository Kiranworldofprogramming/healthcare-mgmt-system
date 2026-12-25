import { connection, NextResponse } from "next/server";
import { mongoClient } from "@/db";

// For uptime checks. Replaces the Spring Boot Admin and actuator health checks.
export async function GET() {
  await connection();
  try {
    await mongoClient().db().command({ ping: 1 });
    return NextResponse.json({ status: "UP" });
  } catch (error) {
    console.error(error);
    return NextResponse.json({ status: "DOWN" }, { status: 503 });
  }
}
