"use client";
import { useI18n } from "@/lib/i18n/provider";
import { FreshnessNotice } from "@/components/checklist/FreshnessNotice";
import Link from "next/link";
import type { Dashboard } from "@/types/dashboard";
import { Card } from "@/components/ui/Card";
import { formatDate } from "@/lib/format";
export function ActionWidgets({ data }: { data: Dashboard }) {
  const { t, locale, text } = useI18n();
  return (
    <div className="grid gap-5 lg:grid-cols-3">
      <Card>
        <h2 className="text-lg font-semibold">{t("Следующее действие")}</h2>
        {data.nextActions.length ? (
          data.nextActions.map((a) => (
            <Link
              className="mt-4 block rounded-xl bg-brand-50 p-4"
              key={a.itemId}
              href={`/cases/${a.caseId}#step-${a.position}`}
            >
              <strong>
                {a.position}. {text(a)}
              </strong>
              <p className="mt-2 text-sm">{t(a.reason)}</p>
              <p className="mt-2 text-xs text-slate-500">{t(a.caseTitle)}</p>
            </Link>
          ))
        ) : (
          <p className="mt-4 text-sm text-slate-500">
            {t(
              "No pending preparation steps. Review your package or start another case.",
            )}
          </p>
        )}
      </Card>
      <Card>
        <h2 className="text-lg font-semibold">{t("Горящие сроки")}</h2>
        {data.deadlineRisks.length ? (
          data.deadlineRisks.map((d) => (
            <Link
              className="mt-4 block rounded-xl bg-amber-50 p-4"
              key={d.documentId}
              href={`/cases/${d.caseId}`}
            >
              <strong className="break-all">{d.filename}</strong>
              <p className="mt-2 text-sm text-amber-900">
                {t(d.reason)}: {formatDate(d.expiresOn, locale)}
              </p>
              <FreshnessNotice freshness={d.freshness} compact />
              {d.plannedSubmissionOn && (
                <p className="text-xs">
                  {t("Подача:")} {formatDate(d.plannedSubmissionOn, locale)}
                </p>
              )}
            </Link>
          ))
        ) : (
          <p className="mt-4 text-sm text-slate-500">
            {t(
              "Близких сроков нет. Задайте плановую дату подачи в кейсе, чтобы сравнить её с документами.",
            )}
          </p>
        )}
      </Card>
      <Card>
        <h2 className="text-lg font-semibold">{t("На проверке у эксперта")}</h2>
        <p className="my-4 text-4xl font-semibold">{data.underReview.length}</p>
        {data.underReview.map((d) => (
          <Link
            className="mt-3 block text-sm font-medium text-brand-700 underline"
            key={d.id}
            href={`/cases/${d.context.caseId}`}
          >
            {d.originalFilename}
          </Link>
        ))}
        {!data.underReview.length && (
          <p className="text-sm text-slate-500">
            {t("Отправленные документы появятся здесь.")}
          </p>
        )}
      </Card>
    </div>
  );
}
