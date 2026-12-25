import "server-only";
import { NextResponse, type NextRequest } from "next/server";
import { MongoNetworkError, MongoServerSelectionError } from "mongodb";
import { z } from "zod";
import { TakenError } from "./accounts";
import { getSessionUser } from "./auth";
import type { Role, SessionUser } from "./types";

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

export const forbidden = () => new ApiError(403, "You do not have access to this");
export const notFound = (what: string) => new ApiError(404, `${what} not found`);

/** Reads and validates a JSON body. */
export async function readBody<S extends z.ZodType>(request: Request, schema: S) {
  let body: unknown;
  try {
    body = await request.json();
  } catch {
    throw new ApiError(400, "Request body must be valid JSON");
  }
  return schema.parse(body);
}

export function toErrorResponse(error: unknown) {
  if (error instanceof ApiError) {
    return NextResponse.json({ message: error.message }, { status: error.status });
  }
  if (error instanceof TakenError) {
    return NextResponse.json({ message: error.message }, { status: 409 });
  }
  if (error instanceof z.ZodError) {
    const errors = error.issues.map((i) => `${i.path.join(".") || "value"}: ${i.message}`);
    return NextResponse.json(
      { message: `Validation failed. ${errors.join("; ")}`, data: errors },
      { status: 400 },
    );
  }
  console.error(error);
  if (error instanceof MongoServerSelectionError || error instanceof MongoNetworkError) {
    return NextResponse.json(
      { message: "The service is temporarily unavailable. Please try again later." },
      { status: 503 },
    );
  }
  return NextResponse.json({ message: "Something went wrong" }, { status: 500 });
}

type Context<P> = { params: Promise<P> };
type Handler<P> = (args: {
  request: NextRequest;
  params: P;
  user: SessionUser;
}) => Promise<NextResponse>;

/** Wraps a route handler with the sign-in check, the role check and error handling. */
export function withRoles<P = object>(roles: Role[], handler: Handler<P>) {
  return async (request: NextRequest, context: Context<P>) => {
    try {
      const user = await getSessionUser();
      if (!user) throw new ApiError(401, "Sign in to continue");
      if (!roles.includes(user.role)) throw forbidden();
      return await handler({ request, params: await context.params, user });
    } catch (error) {
      return toErrorResponse(error);
    }
  };
}
