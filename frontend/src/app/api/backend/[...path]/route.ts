import { NextRequest, NextResponse } from "next/server";
import { backendFetch, MAX_BODY_BYTES } from "@/lib/server/backend-client";
import { accessToken } from "@/lib/server/cookies";
import { enforceOrigin, problem } from "@/lib/server/csrf";
import { getSession } from "@/lib/server/session";
export const runtime = "nodejs";
export const dynamic = "force-dynamic";
type Context = { params: Promise<{ path: string[] }> };
async function proxy(
  request: NextRequest,
  context: Context,
): Promise<Response> {
  const write = !["GET", "HEAD"].includes(request.method);
  if (write) {
    const rejected = enforceOrigin(request);
    if (rejected) return rejected;
  }
  const { path } = await context.params;
  const root = path[0];
  if (
    !root ||
    !new Set([
      "templates",
      "cases",
      "checklist-items",
      "documents",
      "dashboard",
      "notifications",
      "admin",
    ]).has(root) ||
    path.length > 8 ||
    path.some(
      (p) => !/^[a-zA-Z0-9][a-zA-Z0-9._-]*$/.test(p) || p === "." || p === "..",
    ) ||
    request.nextUrl.search.length > 8192
  )
    return problem(404, "RESOURCE_NOT_FOUND", "Resource not found.");
  const token = await accessToken();
  if (!token) return problem(401, "AUTHENTICATION_REQUIRED", "Please sign in.");
  let tooLarge = false;
  try {
    if (root === "admin") {
      const user = await getSession();
      if (!user)
        return problem(401, "AUTHENTICATION_REQUIRED", "Please sign in.");
      if (user.role !== "ADMIN")
        return problem(
          403,
          "ACCESS_DENIED",
          "You do not have permission for this action.",
        );
    }
    const length = request.headers.get("content-length");
    if (length && (!/^\d+$/.test(length) || Number(length) > MAX_BODY_BYTES))
      return problem(413, "FILE_TOO_LARGE", "The request is too large.");
    const headers = new Headers({ Authorization: "Bearer " + token });
    const type = request.headers.get("content-type");
    if (type) headers.set("Content-Type", type);
    let size = 0;
    const body =
      write && request.body
        ? request.body.pipeThrough(
            new TransformStream<Uint8Array, Uint8Array>({
              transform(chunk, controller) {
                size += chunk.byteLength;
                if (size > MAX_BODY_BYTES) {
                  tooLarge = true;
                  throw new Error("Request limit exceeded");
                }
                controller.enqueue(chunk);
              },
            }),
          )
        : null;
    const options: RequestInit & { duplex?: "half" } = {
      method: request.method,
      headers,
      signal: request.signal,
    };
    if (body) {
      options.body = body;
      options.duplex = "half";
    }
    const upstream = await backendFetch(
      "/api/v1/" +
        path.map(encodeURIComponent).join("/") +
        request.nextUrl.search,
      options,
    );
    if (upstream.status >= 300 && upstream.status < 400) {
      await upstream.body?.cancel();
      return problem(
        502,
        "INTERNAL_ERROR",
        "The service returned an invalid response.",
      );
    }
    const out = new Headers({
      "Cache-Control": "private, no-store",
      "X-Content-Type-Options": "nosniff",
    });
    for (const name of [
      "content-type",
      "content-disposition",
      "content-security-policy",
      "etag",
    ]) {
      const value = upstream.headers.get(name);
      if (value) out.set(name, value);
    }
    if (!upstream.headers.get("content-encoding")) {
      const count = upstream.headers.get("content-length");
      if (count) out.set("Content-Length", count);
    }
    return new NextResponse(request.method === "HEAD" ? null : upstream.body, {
      status: upstream.status,
      headers: out,
    });
  } catch {
    return tooLarge
      ? problem(413, "FILE_TOO_LARGE", "The request is too large.")
      : problem(
          502,
          "INTERNAL_ERROR",
          "The service is temporarily unavailable.",
        );
  }
}
export const GET = proxy;
export const HEAD = proxy;
export const POST = proxy;
export const PUT = proxy;
export const PATCH = proxy;
export const DELETE = proxy;
