import { NextResponse } from "next/server";
import { getSession } from "@/lib/server/session";
import { problem } from "@/lib/server/csrf";
export const runtime = "nodejs";
export const dynamic = "force-dynamic";
export async function GET() {
  try {
    const user = await getSession();
    return user
      ? NextResponse.json(
          { user },
          { headers: { "Cache-Control": "no-store" } },
        )
      : problem(401, "AUTHENTICATION_REQUIRED", "Please sign in.");
  } catch {
    return problem(
      502,
      "INTERNAL_ERROR",
      "The service is temporarily unavailable.",
    );
  }
}
