"use client";
import { useI18n } from "@/lib/i18n/provider";
export function Skeleton() {
  const { t } = useI18n();
  return (
    <div
      role="status"
      aria-label={t("Loading")}
      className="grid animate-pulse gap-4"
    >
      <div className="h-8 w-1/3 rounded bg-slate-200" />
      <div className="h-36 rounded-2xl bg-slate-100" />
      <div className="h-36 rounded-2xl bg-slate-100" />
      <span className="sr-only">{t("Loading…")}</span>
    </div>
  );
}
