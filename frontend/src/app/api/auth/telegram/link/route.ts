import type { NextRequest } from "next/server";
import { telegramAuth } from "@/lib/server/telegram";
export const runtime = "nodejs";
export const dynamic = "force-dynamic";
export async function POST(request: NextRequest) {
  return telegramAuth(request, true);
}
export async function DELETE(request: NextRequest) {
  return telegramAuth(request, true);
}
