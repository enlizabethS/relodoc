import "server-only";
import { z } from "zod";
import { NextResponse, type NextRequest } from "next/server";
import { backendFetch } from "./backend-client";
import { enforceOrigin, problem } from "./csrf";
import {
  ACCESS_COOKIE,
  REFRESH_COOKIE,
  applySession,
  cookieValue,
} from "./cookies";
import { serverEnv } from "./env";
import { userSchema } from "@/lib/validators";
const input = z.object({ initData: z.string().min(1).max(16384) }).strict();
const tokenSchema = z.object({
  accessToken: z.string().min(1).max(4096),
  tokenType: z.literal("Bearer"),
  expiresIn: z.number().int().positive().max(1800),
  refreshExpiresAt: z.iso.datetime(),
  user: userSchema,
});
async function read(request: NextRequest) {
  if (
    !request.headers
      .get("content-type")
      ?.toLowerCase()
      .startsWith("application/json")
  )
    return null;
  const reader = request.body?.getReader();
  if (!reader) return null;
  let size = 0;
  const chunks: Uint8Array[] = [];
  try {
    while (true) {
      const part = await reader.read();
      if (part.done) break;
      size += part.value.byteLength;
      if (size > 32768) {
        await reader.cancel();
        return null;
      }
      chunks.push(part.value);
    }
  } finally {
    reader.releaseLock();
  }
  const data = new Uint8Array(size);
  let offset = 0;
  for (const c of chunks) {
    data.set(c, offset);
    offset += c.byteLength;
  }
  try {
    return input.safeParse(
      JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(data)),
    );
  } catch {
    return null;
  }
}
export async function telegramAuth(request: NextRequest, link = false) {
  const rejected = enforceOrigin(request);
  if (rejected) return rejected;
  try {
    const parsed = request.method === "DELETE" ? null : await read(request);
    if (request.method !== "DELETE" && !parsed?.success)
      return problem(400, "INVALID_REQUEST", "Invalid Telegram request.");
    const headers = new Headers({
      Origin: serverEnv().appOrigin,
      "Content-Type": "application/json",
    });
    if (link) {
      const access = request.cookies.get(ACCESS_COOKIE)?.value;
      if (!access)
        return problem(401, "AUTHENTICATION_REQUIRED", "Please sign in.");
      headers.set("Authorization", "Bearer " + access);
    } else {
      const csrf = await backendFetch("/api/v1/auth/csrf");
      if (!csrf.ok) throw new Error();
      const value = z
        .object({
          token: z.string().min(1).max(1024),
          headerName: z.literal("X-XSRF-TOKEN"),
        })
        .parse(await csrf.json());
      const cookie = cookieValue(csrf.headers, "XSRF-TOKEN");
      if (!cookie) throw new Error();
      headers.set("Cookie", "XSRF-TOKEN=" + cookie);
      headers.set(value.headerName, value.token);
    }
    const upstream = await backendFetch(
      link ? "/api/v1/telegram/link" : "/api/v1/auth/telegram",
      {
        method: request.method,
        headers,
        body: parsed?.success ? JSON.stringify(parsed.data) : null,
        signal: request.signal,
      },
    );
    if (!upstream.ok) {
      const code = upstream.status;
      return problem(
        [400, 401, 403, 409, 429].includes(code) ? code : 502,
        code === 401
          ? "INVALID_TOKEN"
          : code === 409
            ? "CONFLICT"
            : "INVALID_REQUEST",
        "Telegram connection could not be completed.",
      );
    }
    if (link)
      return NextResponse.json(
        { linked: request.method !== "DELETE" },
        { headers: { "Cache-Control": "no-store" } },
      );
    const token = tokenSchema.parse(await upstream.json());
    const refresh = cookieValue(upstream.headers, REFRESH_COOKIE);
    if (!refresh) throw new Error();
    const response = NextResponse.json(
      { user: token.user },
      { headers: { "Cache-Control": "no-store" } },
    );
    applySession(response, token, refresh);
    return response;
  } catch {
    return problem(
      502,
      "INTERNAL_ERROR",
      "Telegram connection is temporarily unavailable.",
    );
  }
}
