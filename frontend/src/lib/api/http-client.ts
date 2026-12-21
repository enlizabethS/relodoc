"use client";
import { ApiError } from "./api-error";
export interface ApiOptions
  extends Omit<RequestInit, "body" | "credentials" | "redirect"> {
  json?: unknown;
  body?: FormData | Blob | ArrayBuffer | string | URLSearchParams | null;
}
// One in-flight refresh per tab; Web Locks also serialize auth writes across tabs.
let refreshing: Promise<boolean> | null = null;
let authQueue: Promise<void> = Promise.resolve();
function exclusiveAuth<T>(action: () => Promise<T>): Promise<T> {
  const run = authQueue.then(async () =>
    navigator.locks
      ? await navigator.locks.request(
          "relodoc-refresh",
          async () => await action(),
        )
      : await action(),
  );
  authQueue = run.then(
    () => undefined,
    () => undefined,
  );
  return run;
}
async function refresh(): Promise<boolean> {
  if (!refreshing) {
    const attempt = async () => {
      try {
        const r = await fetch("/api/auth/refresh", {
          method: "POST",
          credentials: "same-origin",
          cache: "no-store",
          redirect: "error",
        });
        if (r.ok) return true;
        if (r.status === 401) {
          window.dispatchEvent(new Event("relodoc:unauthorized"));
          return false;
        }
        throw await ApiError.from(r);
      } catch (e) {
        if (e instanceof ApiError) throw e;
        throw new ApiError({
          status: 0,
          detail: "Check your connection and try again.",
        });
      }
    };
    refreshing = exclusiveAuth(attempt).finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}
function prepare(options: ApiOptions): RequestInit {
  const { json, body, ...rest } = options;
  const headers = new Headers(options.headers);
  const init: RequestInit = {
    ...rest,
    headers,
    credentials: "same-origin",
    cache: "no-store",
    redirect: "error",
  };
  if (json !== undefined) {
    headers.set("Content-Type", "application/json");
    init.body = JSON.stringify(json);
  } else if (body !== undefined) init.body = body;
  return init;
}
async function send(url: string, options: ApiOptions): Promise<Response> {
  try {
    return await fetch(url, prepare(options));
  } catch (e) {
    if (e instanceof DOMException && e.name === "AbortError") throw e;
    throw new ApiError({
      status: 0,
      detail: "Check your connection and try again.",
    });
  }
}
export async function authRequest<T>(
  action: "login" | "register" | "logout" | "demo",
  options: ApiOptions = {},
): Promise<T> {
  const r = await exclusiveAuth(() =>
    send("/api/auth/" + action, { ...options, method: "POST" }),
  );
  if (!r.ok) throw await ApiError.from(r);
  return r.status === 204 ? (undefined as T) : ((await r.json()) as T);
}
async function withSession(
  url: string,
  options: ApiOptions,
): Promise<Response> {
  let response = await send(url, options);
  if (response.status === 401 && (await refresh())) {
    response = await send(url, options);
    if (response.status === 401) {
      window.dispatchEvent(new Event("relodoc:unauthorized"));
    }
  }
  if (!response.ok) throw await ApiError.from(response);
  return response;
}
export async function sessionRequest<T>(): Promise<T> {
  const response = await withSession("/api/auth/session", {});
  return (await response.json()) as T;
}
export async function apiResponse(
  path: string,
  options: ApiOptions = {},
): Promise<Response> {
  if (
    !path.startsWith("/") ||
    path.startsWith("//") ||
    /[\\\r\n#]/.test(path)
  ) {
    throw new Error("Use an API-relative path.");
  }
  const url = new URL("/api/backend" + path, "https://relodoc.invalid");
  if (!url.pathname.startsWith("/api/backend/")) {
    throw new Error("Use an API-relative path.");
  }
  return withSession(url.pathname + url.search, options);
}
export async function api<T>(
  path: string,
  options: ApiOptions = {},
): Promise<T> {
  const r = await apiResponse(path, options);
  return r.status === 204 ? (undefined as T) : ((await r.json()) as T);
}
export function queryString(
  values: Record<string, string | number | undefined>,
): string {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(values))
    if (value !== undefined) params.set(key, String(value));
  const result = params.toString();
  return result ? "?" + result : "";
}
