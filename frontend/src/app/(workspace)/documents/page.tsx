"use client";
import { useI18n } from "@/lib/i18n/provider";
import { useState } from "react";
import { useDocuments } from "@/hooks/useDocuments";
import { DocumentCard } from "@/components/documents/DocumentCard";
import { Select } from "@/components/ui/Select";
import { Skeleton } from "@/components/ui/Skeleton";
import { EmptyState } from "@/components/ui/EmptyState";
import { Alert, Pagination, errorMessage } from "@/components/ui/Alert";
import { statusLabels } from "@/components/documents/ReviewStatusBadge";
import type { DocumentStatus } from "@/types/document";
export default function Documents() {
  const { t, locale } = useI18n();
  const [status, setStatus] = useState<DocumentStatus | "">("");
  const [page, setPage] = useState(0);
  const q = useDocuments({ page, size: 12, ...(status ? { status } : {}) });
  return (
    <>
      <h1 className="page-title mb-6">{t("Your documents")}</h1>
      <div className="mb-6 max-w-xs">
        <Select
          label={t("Review status")}
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as DocumentStatus | "");
            setPage(0);
          }}
        >
          <option value="">{t("All statuses")}</option>
          {Object.entries(statusLabels).map(([v, label]) => (
            <option key={v} value={v}>
              {t(label)}
            </option>
          ))}
        </Select>
      </div>
      {q.isPending ? (
        <Skeleton />
      ) : q.isError ? (
        <Alert retry={() => void q.refetch()}>
          {errorMessage(q.error, locale)}
        </Alert>
      ) : (
        <>
          {q.data.content.length ? (
            <div className="grid gap-4 lg:grid-cols-2">
              {q.data.content.map((d) => (
                <div key={d.id}>
                  <p className="text-sm text-slate-500">
                    {t(d.context.caseTitle)} · {t(d.context.requirementTitle)}
                  </p>
                  <DocumentCard document={d} />
                </div>
              ))}
            </div>
          ) : (
            <EmptyState title={t("No documents match")}>
              {t("Upload documents from a case checklist.")}
            </EmptyState>
          )}
          <Pagination
            page={page}
            totalPages={q.data.totalPages}
            onChange={setPage}
          />
        </>
      )}
    </>
  );
}
