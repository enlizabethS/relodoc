import "server-only";
import { headers } from "next/headers";
import { safeNext } from "@/lib/validators";
import { redirect } from "next/navigation";
import { accessToken } from "./cookies";
import { backendFetch } from "./backend-client";
import { userSchema } from "@/lib/validators";
import type { CurrentUserResponse, UserRole } from "@/types/auth";
export async function getSession(): Promise<CurrentUserResponse | null> {
  const token = await accessToken();
  if (!token) return null;
  const response = await backendFetch("/api/v1/auth/me", {
    headers: { Authorization: "Bearer " + token },
  });
  if (response.status === 401) return null;
  if (!response.ok) throw new Error("Session lookup failed");
  return userSchema.parse(await response.json());
}
export async function requireUser(
  role?: UserRole,
): Promise<CurrentUserResponse> {
  const user = await getSession();
  if (!user)
    redirect(
      "/login?next=" +
        encodeURIComponent(
          safeNext(
            (await headers()).get("x-relodoc-return-to") ??
              (role === "ADMIN" ? "/admin/reviews" : "/dashboard"),
          ),
        ),
    );
  if (role === "ADMIN" && user.role !== "ADMIN") redirect("/dashboard");
  return user;
}
