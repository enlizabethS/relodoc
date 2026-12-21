"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import { useState } from "react";
import { useCases } from "@/hooks/useCases";
import { CaseCard } from "@/components/cases/CaseCard";
import { Select } from "@/components/ui/Select";
import { Skeleton } from "@/components/ui/Skeleton";
import { EmptyState } from "@/components/ui/EmptyState";
import { Alert, Pagination, errorMessage } from "@/components/ui/Alert";
import type { CaseStatus } from "@/types/relocation";
export default function Cases() {
  const { t, locale } = useI18n();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<CaseStatus>("ACTIVE");
  const q = useCases({ page, size: 12, status });
  return (
    <div className="grid gap-6">
      <div className="flex flex-wrap justify-between gap-4">
        <h1 className="page-title">{t("My cases")}</h1>
        <Link className="button button-primary" href="/cases/new">
          {t("+ New case")}
        </Link>
      </div>
      <div className="max-w-xs">
        <Select
          label={t("Status")}
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as CaseStatus);
            setPage(0);
          }}
        >
          <option value="ACTIVE">{t("Active")}</option>
          <option value="ARCHIVED">{t("Archived")}</option>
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
            <div className="grid gap-5 lg:grid-cols-2">
              {q.data.content.map((c) => (
                <CaseCard key={c.id} item={c} />
              ))}
            </div>
          ) : (
            <EmptyState title={t("No cases here yet")}>
              {t("Create a case to start a checklist.")}
            </EmptyState>
          )}
          <Pagination
            page={page}
            totalPages={q.data.totalPages}
            onChange={setPage}
          />
        </>
      )}
    </div>
  );
}
