"use client";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { RequireAuth } from "@/components/auth/AuthProvider";
import { Sidebar } from "./Sidebar";
import { Header } from "./Header";
import { MobileNavigation } from "./MobileNavigation";
export function AppShell({ children }: { children: ReactNode }) {
  const admin = usePathname().startsWith("/admin");
  return (
    <RequireAuth role={admin ? "ADMIN" : "USER"}>
      <div className="min-h-screen md:grid md:grid-cols-[230px_minmax(0,1fr)]">
        <Sidebar />
        <div className="min-w-0">
          <Header />
          <MobileNavigation />
          <main id="main-content" className="mx-auto max-w-7xl p-5 md:p-10">
            {children}
          </main>
        </div>
      </div>
    </RequireAuth>
  );
}
