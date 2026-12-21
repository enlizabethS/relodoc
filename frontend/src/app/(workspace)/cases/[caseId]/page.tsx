"use client";
import { CaseExtensions } from "@/components/workspace/CaseExtensions";
import { use } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { useCase } from "@/hooks/useCases";
import { FinanceCalculator } from "@/components/finance/FinanceCalculator";
import type { FinanceRoute } from "@/lib/finance/calculator";
import { CaseHeader } from "@/components/cases/CaseHeader";
import { ChecklistList } from "@/components/checklist/ChecklistList";
import { Skeleton } from "@/components/ui/Skeleton";
import { Alert, errorMessage } from "@/components/ui/Alert";
export default function CasePage({
  params,
}: {
  params: Promise<{ caseId: string }>;
}) {
  const { t, locale } = useI18n();
  const { caseId } = use(params);
  const q = useCase(caseId);
  if (q.isPending) return <Skeleton />;
  if (q.isError)
    return (
      <Alert retry={() => void q.refetch()}>
        {errorMessage(q.error, locale)}
      </Alert>
    );
  const route = new Set(["AT", "DE", "ES", "PT", "AE"]).has(q.data.countryCode)
    ? q.data.countryCode
    : "AT";
  return (
    <>
      <CaseHeader item={q.data} />
      {q.data.status === "ARCHIVED" && (
        <p className="mb-5 rounded-xl bg-amber-50 p-4 text-sm">
          {t(
            "This case is archived. Restore it to update steps and documents.",
          )}
        </p>
      )}
      <details className="mb-8 rounded-xl border bg-white p-4">
        <summary className="cursor-pointer font-semibold">
          {t("Financial evidence calculator")}
        </summary>
        <FinanceCalculator
          initialRoute={route as FinanceRoute}
          targetSubmissionDate={q.data.targetSubmissionDate}
        />
      </details>
      <CaseExtensions
        caseId={caseId}
        revision={`${q.data.version}:${q.data.items.map((item) => item.version).join(",")}`}
        archived={q.data.status === "ARCHIVED"}
      >
        <ChecklistList
          items={q.data.items}
          archived={q.data.status === "ARCHIVED"}
        />
      </CaseExtensions>
    </>
  );
}
