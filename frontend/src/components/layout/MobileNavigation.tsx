"use client";
import { useI18n } from "@/lib/i18n/provider";
import { Navigation } from "./Sidebar";
export function MobileNavigation() {
  const { t } = useI18n();
  return (
    <nav
      aria-label={t("Mobile navigation")}
      className="flex gap-2 overflow-x-auto border-b bg-white px-4 py-2 md:hidden"
    >
      <Navigation />
    </nav>
  );
}
