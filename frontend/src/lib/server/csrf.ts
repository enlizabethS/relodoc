import "server-only";
import { NextResponse, type NextRequest } from "next/server";
import { serverEnv } from "./env";
import type { ErrorCode } from "@/types/api";
export function problem(
  status: number,
  code: ErrorCode,
  detail: string,
): NextResponse {
  return NextResponse.json(
    {
      type: "urn:relodoc:error:" + code.toLowerCase(),
      title: code.replaceAll("_", " "),
      status,
      detail,
      code,
    },
    {
      status,
      headers: {
        "Content-Type": "application/problem+json",
        "Cache-Control": "no-store",
      },
    },
  );
}
export function enforceOrigin(request: NextRequest): NextResponse | null {
  if (
    request.headers.get("origin") !== serverEnv().appOrigin ||
    request.headers.get("sec-fetch-site") === "cross-site"
  )
    return problem(403, "CSRF_REJECTED", "This request is not allowed.");
  return null;
}
