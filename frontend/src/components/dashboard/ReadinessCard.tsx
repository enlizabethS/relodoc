"use client";
import { useI18n } from "@/lib/i18n/provider";
import type { RelocationCase } from "@/types/relocation";
import { Card } from "@/components/ui/Card";
import { DualProgress } from "@/components/preparation/DualProgress";
export function ReadinessCard({ cases }: { cases: RelocationCase[] }) {
  const { t, locale } = useI18n();
  const active = cases.filter((c) => c.status === "ACTIVE");
  const category = new Intl.PluralRules(locale).select(active.length);
  const caseLabel =
    locale === "ru"
      ? category === "one"
        ? "active case"
        : category === "few"
          ? "active cases (few)"
          : "active cases"
      : active.length === 1
        ? "active case"
        : "active cases";
  const value = active.length
    ? Math.round(
        active.reduce((sum, c) => sum + c.readiness, 0) / active.length,
      )
    : 0;
  return (
    <Card>
      <p className="eyebrow">{t("Your progress")}</p>
      <p className="my-5 text-4xl font-semibold">
        {active.length}{" "}
        <span className="text-base font-normal text-slate-500">
          {t(caseLabel)}
        </span>
      </p>
      <DualProgress
        self={value}
        expert={
          active.length
            ? Math.round(
                active.reduce(
                  (sum, c) => sum + (c.expertReviewedPercent ?? 0),
                  0,
                ) / active.length,
              )
            : 0
        }
      />
    </Card>
  );
}
