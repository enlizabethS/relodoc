"use client";
import type { Freshness } from "@/types/relocation";
import { useI18n } from "@/lib/i18n/provider";
import { formatDate } from "@/lib/format";
export function FreshnessNotice({
  freshness,
  compact = false,
}: {
  freshness: Freshness;
  compact?: boolean;
}) {
  const { t, locale } = useI18n();
  if (!freshness) return null;
  return (
    <div className="my-4 grid gap-2 text-sm">
      {!compact && freshness.earliestSafeIssueDate && (
        <p className="rounded-lg bg-brand-50 p-3">
          {t("Earliest safe issue date")}:{" "}
          <strong>{formatDate(freshness.earliestSafeIssueDate, locale)}</strong>{" "}
          ·{" "}
          {freshness.daysUntilSafeIssue !== null &&
          freshness.daysUntilSafeIssue > 0 ? (
            <>
              {t("Days until the safe window")}: {freshness.daysUntilSafeIssue}
            </>
          ) : (
            t("The safe issue window has started")
          )}
        </p>
      )}
      {freshness.expiresBeforeSubmission && (
        <p
          role="alert"
          className="rounded-lg border border-amber-200 bg-amber-50 p-3 font-medium text-amber-900"
        >
          {t("The document will expire before submission to the authority")}
          {freshness.earliestSafeIssueDate ? (
            <>
              {" "}
              — {t("renew on or after")}{" "}
              {formatDate(freshness.earliestSafeIssueDate, locale)}
            </>
          ) : (
            <> — {t("renew it before filing and confirm the validity rule")}</>
          )}
          .
        </p>
      )}
    </div>
  );
}
