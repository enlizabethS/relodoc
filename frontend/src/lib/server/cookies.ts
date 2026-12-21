import "server-only";
import { cookies } from "next/headers";
import { NextResponse } from "next/server";
import { serverEnv } from "./env";
import type { TokenResponse } from "@/types/auth";
export const ACCESS_COOKIE = "relodoc_access";
export const REFRESH_COOKIE = "relodoc_refresh";
export function cookieValue(headers: Headers, name: string): string | null {
  for (const entry of headers.getSetCookie()) {
    const pair = entry.split(";", 1)[0];
    if (pair?.startsWith(name + "=")) {
      const value = pair.slice(name.length + 1);
      if (value && !/[;\r\n]/.test(value)) return value;
    }
  }
  return null;
}
export async function accessToken(): Promise<string | null> {
  return (await cookies()).get(ACCESS_COOKIE)?.value ?? null;
}
export function applySession(
  response: NextResponse,
  token: TokenResponse,
  refresh: string,
): void {
  const base = {
    httpOnly: true,
    secure: serverEnv().secureCookies,
    sameSite: "lax" as const,
  };
  const deadline = new Date(token.refreshExpiresAt);
  if (
    !Number.isFinite(deadline.getTime()) ||
    deadline.getTime() <= Date.now() ||
    !Number.isInteger(token.expiresIn) ||
    token.expiresIn < 1 ||
    token.expiresIn > 1800
  )
    throw new Error("Invalid upstream session");
  response.cookies.set(ACCESS_COOKIE, token.accessToken, {
    ...base,
    path: "/",
    maxAge: token.expiresIn,
  });
  response.cookies.set(REFRESH_COOKIE, refresh, {
    ...base,
    path: "/api/auth",
    expires: deadline,
  });
}
export function clearSession(response: NextResponse): void {
  const base = {
    httpOnly: true,
    secure: serverEnv().secureCookies,
    sameSite: "lax" as const,
    maxAge: 0,
  };
  response.cookies.set(ACCESS_COOKIE, "", { ...base, path: "/" });
  response.cookies.set(REFRESH_COOKIE, "", { ...base, path: "/api/auth" });
}
