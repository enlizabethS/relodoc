"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import type { RelocationDocument } from "@/types/document";
import { Card } from "@/components/ui/Card";
import { EmptyState } from "@/components/ui/EmptyState";
import { formatDate, daysUntil } from "@/lib/format";
export function ExpiryAlerts({
  documents,
}: {
  documents: RelocationDocument[];
}) {
  const { t, locale } = useI18n();
  return (
    <Card>
      <h2 className="mb-5 text-xl font-semibold">
        {t("Keep an eye on these")}
      </h2>
      {documents.length === 0 ? (
        <EmptyState title={t("No upcoming expiries")}>
          {t(
            "Your dashboard will flag documents approaching their expiry date.",
          )}
        </EmptyState>
      ) : (
        <ul className="divide-y divide-slate-100">
          {documents.map((d) => (
            <li
              key={d.id}
              className="flex flex-wrap justify-between gap-3 py-4"
            >
              <div>
                <Link
                  className="font-semibold hover:underline"
                  href={`/cases/${d.context.caseId}`}
                >
                  {d.originalFilename}
                </Link>
                <p className="text-sm text-slate-500">
                  {t(d.context.caseTitle)}
                </p>
              </div>
              <span className="text-sm font-semibold text-amber-800">
                {d.expiresOn && daysUntil(d.expiresOn) < 0
                  ? t("Expired")
                  : t("Expires")}{" "}
                {formatDate(d.expiresOn, locale)}
              </span>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
