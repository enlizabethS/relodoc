"use client";
import { useState } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { useDocumentHistory } from "@/hooks/useDocuments";
import { DocumentCard } from "./DocumentCard";
import { Alert, Pagination, errorMessage } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
export function DocumentHistory({
  itemId,
  archived,
}: {
  itemId: string;
  archived: boolean;
}) {
  const { t, locale } = useI18n();
  const [page, setPage] = useState(0);
  const [open, setOpen] = useState(false);
  const current = useDocumentHistory(itemId);
  const history = useDocumentHistory(itemId, page, open && page > 0);
  if (current.isPending) return <Skeleton />;
  if (current.isError)
    return (
      <Alert retry={() => void current.refetch()}>
        {errorMessage(current.error, locale)}
      </Alert>
    );
  const latest = current.data.content[0];
  if (!latest) return null;
  const past =
    page === 0 ? current.data.content.slice(1) : (history.data?.content ?? []);
  return (
    <>
      <DocumentCard document={latest} readOnly={archived} />
      {current.data.totalElements > 1 && (
        <details
          className="mt-4 rounded-xl border p-4"
          onToggle={(e) => setOpen(e.currentTarget.open)}
        >
          <summary className="cursor-pointer font-semibold">
            {t("Previous uploads")} ({current.data.totalElements - 1})
          </summary>
          <p className="mt-3 text-xs text-slate-500">
            {t(
              "Older copies and expert comments are preserved. Only the latest live upload determines readiness.",
            )}
          </p>
          {page > 0 && history.isPending ? (
            <Skeleton />
          ) : history.isError ? (
            <Alert>{errorMessage(history.error, locale)}</Alert>
          ) : (
            past.map((doc) => (
              <DocumentCard
                key={doc.id}
                document={doc}
                readOnly={archived}
                historical
              />
            ))
          )}
          <Pagination
            page={page}
            totalPages={current.data.totalPages}
            onChange={setPage}
          />
        </details>
      )}
    </>
  );
}
