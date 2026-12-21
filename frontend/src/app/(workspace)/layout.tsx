import type { ReactNode } from "react";
import { headers } from "next/headers";
import { requireUser } from "@/lib/server/session";
import { AppShell } from "@/components/layout/AppShell";
export default async function WorkspaceLayout({
  children,
}: {
  children: ReactNode;
}) {
  const path = (await headers()).get("x-relodoc-return-to") ?? "/dashboard";
  await requireUser(path.startsWith("/admin/") ? "ADMIN" : "USER");
  return <AppShell>{children}</AppShell>;
}
