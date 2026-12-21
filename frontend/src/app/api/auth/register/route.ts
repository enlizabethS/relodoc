import type { NextRequest } from "next/server";
import { handleAuth } from "@/lib/server/backend-client";
export const runtime = "nodejs";
export const dynamic = "force-dynamic";
export async function POST(request: NextRequest) {
  return handleAuth(request, "register");
}
