"use client";
import { useI18n } from "@/lib/i18n/provider";
import { ActionWidgets } from "@/components/dashboard/ActionWidgets";
import Link from "next/link";
import { useDashboard } from "@/hooks/useDashboard";
import { ReadinessCard } from "@/components/dashboard/ReadinessCard";
import { ExpiryAlerts } from "@/components/dashboard/ExpiryAlerts";
import { CaseCard } from "@/components/cases/CaseCard";
import { Card } from "@/components/ui/Card";
import { Skeleton } from "@/components/ui/Skeleton";
import { EmptyState } from "@/components/ui/EmptyState";
import { Alert, errorMessage } from "@/components/ui/Alert";
import { statusLabels } from "@/components/documents/ReviewStatusBadge";
import type { DocumentStatus } from "@/types/document";
export default function Dashboard() {
  const { t, locale } = useI18n();
  const query = useDashboard();
  if (query.isPending) return <Skeleton />;
  if (query.isError)
    return (
      <Alert retry={() => void query.refetch()}>
        {errorMessage(query.error, locale)}
      </Alert>
    );
  const data = query.data;
  return (
    <div className="grid gap-7">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="eyebrow">{t("A clearer picture")}</p>
          <h1 className="page-title mt-2">{t("Your overview")}</h1>
        </div>
        <Link className="button button-primary" href="/cases/new">
          {t("+ New case")}
        </Link>
      </div>
      <p className="text-sm text-slate-500">
        {t(
          "Процент показывает готовность вашего чек-листа, а не решение ведомства.",
        )}
      </p>
      <ActionWidgets data={data} />
      <div className="grid gap-5 lg:grid-cols-3">
        <ReadinessCard cases={data.cases} />
        <Card className="lg:col-span-2">
          <h2 className="mb-5 font-semibold">{t("Document readiness")}</h2>
          <div className="grid grid-cols-2 gap-6 sm:grid-cols-4">
            {(Object.keys(statusLabels) as DocumentStatus[]).map((status) => (
              <div key={status}>
                <p className="text-3xl font-semibold">
                  {data.documentCounts[status] ?? 0}
                </p>
                <p className="mt-2 text-sm text-slate-500">
                  {t(statusLabels[status])}
                </p>
              </div>
            ))}
          </div>
          <Link
            href="/notifications"
            className="mt-6 block text-sm font-semibold text-brand-700"
          >
            {data.unreadNotifications} {t("unread notifications →")}
          </Link>
        </Card>
      </div>
      <ExpiryAlerts documents={data.expiryWarnings} />
      <h2 className="text-xl font-semibold">{t("Your relocation cases")}</h2>
      {data.cases.length ? (
        <div className="grid gap-5 lg:grid-cols-2">
          {data.cases.map((c) => (
            <CaseCard key={c.id} item={c} />
          ))}
        </div>
      ) : (
        <EmptyState title={t("Your next chapter starts here")}>
          <Link href="/cases/new" className="text-brand-700 underline">
            {t("Create your first relocation case")}
          </Link>
        </EmptyState>
      )}
    </div>
  );
}
