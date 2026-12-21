"use client";
import { useI18n } from "@/lib/i18n/provider";
export function Progress({
  value,
  label = "Readiness",
}: {
  value: number;
  label?: string;
}) {
  const { t } = useI18n();
  const bounded = Math.max(0, Math.min(100, value));
  return (
    <div>
      <div className="mb-2 flex justify-between text-sm">
        <span>{t(label)}</span>
        <strong>{bounded}%</strong>
      </div>
      <div
        role="progressbar"
        aria-label={t(label)}
        aria-valuenow={bounded}
        aria-valuemin={0}
        aria-valuemax={100}
        className="h-2 overflow-hidden rounded-full bg-slate-100"
      >
        <div
          className="h-full rounded-full bg-brand-500 transition-all"
          style={{ width: bounded + "%" }}
        />
      </div>
    </div>
  );
}
