import "server-only";
import { NextResponse, type NextRequest } from "next/server";
import { z } from "zod";
import { serverEnv } from "./env";
import {
  applySession,
  clearSession,
  cookieValue,
  REFRESH_COOKIE,
} from "./cookies";
import { enforceOrigin, problem } from "./csrf";
import { loginSchema, registerSchema, userSchema } from "@/lib/validators";
import type { TokenResponse } from "@/types/auth";
export const MAX_BODY_BYTES = 12 * 1024 * 1024;
export async function backendFetch(
  path: string,
  options: RequestInit = {},
): Promise<Response> {
  if (
    !path.startsWith("/api/v1/") ||
    path.includes("\\") ||
    path.includes("..")
  )
    throw new Error("Invalid backend path");
  const timeout = path.includes("/export/") ? 120000 : 30000;
  const headers = new Headers(options.headers);
  headers.set("Accept", "application/json");
  headers.set("Accept-Encoding", "identity");
  return fetch(serverEnv().backendOrigin + path, {
    ...options,
    headers,
    cache: "no-store",
    redirect: "manual",
    signal: options.signal
      ? AbortSignal.any([options.signal, AbortSignal.timeout(timeout)])
      : AbortSignal.timeout(timeout),
  });
}
const tokenSchema = z.object({
  accessToken: z.string().min(1).max(4096),
  tokenType: z.literal("Bearer"),
  expiresIn: z.number().int().positive().max(1800),
  refreshExpiresAt: z.iso.datetime(),
  user: userSchema,
});
async function authHeaders(refresh: string | null): Promise<Headers> {
  const csrf = await backendFetch("/api/v1/auth/csrf");
  if (!csrf.ok) throw new Error("CSRF handshake failed");
  const data = z
    .object({
      token: z.string().min(1).max(1024),
      headerName: z.literal("X-XSRF-TOKEN"),
    })
    .parse(await csrf.json());
  const value = cookieValue(csrf.headers, "XSRF-TOKEN");
  if (!value) throw new Error("Missing CSRF cookie");
  const headers = new Headers({
    Origin: serverEnv().appOrigin,
    "Content-Type": "application/json",
    "X-XSRF-TOKEN": data.token,
  });
  headers.set(
    "Cookie",
    "XSRF-TOKEN=" + value + (refresh ? "; relodoc_refresh=" + refresh : ""),
  );
  return headers;
}
async function upstreamError(upstream: Response): Promise<NextResponse> {
  if (![400, 401, 403, 404, 409, 413, 415, 429].includes(upstream.status))
    return problem(
      502,
      "INTERNAL_ERROR",
      "The service could not complete this request.",
    );
  const { problemSchema } = await import("@/lib/validators");
  const parsed = problemSchema.safeParse(
    await upstream.json().catch(() => null),
  );
  return parsed.success
    ? NextResponse.json(parsed.data, {
        status: upstream.status,
        headers: {
          "Content-Type": "application/problem+json",
          "Cache-Control": "no-store",
        },
      })
    : problem(
        upstream.status,
        upstream.status === 401 ? "INVALID_CREDENTIALS" : "INVALID_REQUEST",
        "The request could not be completed.",
      );
}
export async function handleAuth(
  request: NextRequest,
  action: "login" | "register" | "refresh" | "logout" | "demo",
): Promise<NextResponse> {
  const rejected = enforceOrigin(request);
  if (rejected) return rejected;
  try {
    const raw = request.cookies.get(REFRESH_COOKIE)?.value;
    const refresh =
      (action === "refresh" || action === "logout") &&
      raw &&
      raw.length <= 4096 &&
      /^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(raw)
        ? raw
        : null;
    if (action === "refresh" && !refresh) {
      const r = problem(401, "AUTHENTICATION_REQUIRED", "Please sign in.");
      clearSession(r);
      return r;
    }
    let body: string | undefined;
    if (action === "login" || action === "register" || action === "demo") {
      if (
        !request.headers
          .get("content-type")
          ?.toLowerCase()
          .startsWith("application/json")
      )
        return problem(415, "INVALID_REQUEST", "Send a JSON request.");
      const reader = request.body?.getReader();
      const chunks: Uint8Array[] = [];
      let size = 0;
      if (!reader)
        return problem(400, "INVALID_REQUEST", "A request body is required.");
      try {
        while (true) {
          const part = await reader.read();
          if (part.done) break;
          size += part.value.byteLength;
          if (size > 16384) {
            await reader.cancel();
            return problem(413, "FILE_TOO_LARGE", "The request is too large.");
          }
          chunks.push(part.value);
        }
      } finally {
        reader.releaseLock();
      }
      const bytes = new Uint8Array(size);
      let offset = 0;
      for (const c of chunks) {
        bytes.set(c, offset);
        offset += c.byteLength;
      }
      let input: unknown;
      try {
        input = JSON.parse(new TextDecoder().decode(bytes));
      } catch {
        return problem(400, "INVALID_REQUEST", "Invalid JSON.");
      }
      const parsed = (
        action === "demo"
          ? z.object({ role: z.enum(["USER", "ADMIN"]) }).strict()
          : action === "login"
            ? loginSchema
            : registerSchema
      ).safeParse(input);
      if (!parsed.success)
        return problem(
          400,
          "INVALID_REQUEST",
          parsed.error.issues[0]?.message ?? "Invalid credentials.",
        );
      body = JSON.stringify(parsed.data);
    }
    const headers = await authHeaders(refresh);
    const options: RequestInit = {
      method: "POST",
      headers,
      signal: request.signal,
    };
    if (body !== undefined) options.body = body;
    const upstream = await backendFetch("/api/v1/auth/" + action, options);
    if (!upstream.ok) {
      const r = await upstreamError(upstream);
      if (action === "refresh" && upstream.status === 401) clearSession(r);
      return r;
    }
    if (action === "logout") {
      const r = new NextResponse(null, {
        status: 204,
        headers: { "Cache-Control": "no-store" },
      });
      clearSession(r);
      return r;
    }
    const token: TokenResponse = tokenSchema.parse(await upstream.json());
    const replacement = cookieValue(upstream.headers, REFRESH_COOKIE);
    if (!replacement) throw new Error("Missing refresh cookie");
    const r = NextResponse.json(
      { user: token.user },
      {
        status: action === "register" ? 201 : 200,
        headers: { "Cache-Control": "no-store" },
      },
    );
    applySession(r, token, replacement);
    return r;
  } catch {
    return problem(
      502,
      "INTERNAL_ERROR",
      "The service is temporarily unavailable.",
    );
  }
}
