import "server-only";
export interface ServerEnv {
  backendOrigin: string;
  appOrigin: string;
  secureCookies: boolean;
}
export function serverEnv(): ServerEnv {
  const backend = new URL(
    process.env.BACKEND_INTERNAL_URL ?? "http://localhost:8080",
  );
  const app = new URL(
    process.env.PUBLIC_APP_URL?.trim() ||
      process.env.APP_BASE_URL ||
      "http://localhost:3000",
  );
  const secure =
    app.protocol === "https:"
      ? "true"
      : (process.env.AUTH_COOKIE_SECURE ?? "false");
  for (const url of [backend, app])
    if (
      !["http:", "https:"].includes(url.protocol) ||
      url.username ||
      url.password ||
      url.pathname !== "/" ||
      url.search ||
      url.hash
    )
      throw new Error("Invalid server origin configuration");
  if (!["true", "false"].includes(secure))
    throw new Error("Invalid cookie configuration");
  if (app.protocol === "https:" && secure !== "true")
    throw new Error("HTTPS requires secure cookies");
  if (
    app.protocol === "http:" &&
    !["localhost", "127.0.0.1", "[::1]"].includes(app.hostname)
  )
    throw new Error("Public origin must use HTTPS");
  return {
    backendOrigin: backend.origin,
    appOrigin: app.origin,
    secureCookies: secure === "true",
  };
}
