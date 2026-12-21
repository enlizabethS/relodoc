"use client";
import { useI18n } from "@/lib/i18n/provider";
import { useState } from "react";
import { useReviewQueue } from "@/hooks/useDocuments";
import { DocumentPreview } from "@/components/documents/DocumentPreview";
import { ReviewStatusBadge } from "@/components/documents/ReviewStatusBadge";
import { ReviewForm } from "./ReviewForm";
import { Card } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Alert, Pagination, errorMessage } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
import { EmptyState } from "@/components/ui/EmptyState";
import { formatDate } from "@/lib/format";
import type { RelocationDocument } from "@/types/document";
export function ReviewQueue() {
  const { t, locale, text } = useI18n();
  const [page, setPage] = useState(0);
  const q = useReviewQueue({ page, size: 10 });
  const [preview, setPreview] = useState<RelocationDocument | null>(null);
  if (q.isPending) return <Skeleton />;
  if (q.isError)
    return (
      <Alert retry={() => void q.refetch()}>
        {errorMessage(q.error, locale)}
      </Alert>
    );
  return (
    <>
      {q.data.content.length ? (
        <div className="grid gap-5 lg:grid-cols-2">
          {q.data.content.map((d) => (
            <Card key={d.id}>
              <div className="flex flex-wrap items-start justify-between gap-3">
                <h2 className="text-lg font-semibold">
                  {t(d.context.ownerName)}
                </h2>
                <ReviewStatusBadge status={d.status} />
              </div>
              <p className="my-2 text-sm text-slate-500">
                {d.context.countryCode} · {t(d.context.caseTitle)}
              </p>
              <h3 className="font-semibold">
                {text({
                  title: d.context.requirementTitle,
                  instructions: d.context.requirementInstructions,
                  localization: d.context.requirementLocalization,
                })}
              </h3>
              <p className="my-3 whitespace-pre-wrap text-sm text-slate-600">
                {text(
                  {
                    title: d.context.requirementTitle,
                    instructions: d.context.requirementInstructions,
                    localization: d.context.requirementLocalization,
                  },
                  "body",
                )}
              </p>
              <p className="mb-4 break-all text-sm">
                {d.originalFilename} · {t("Version prefix")}
                {d.uploadRevision}
                {t("· Expiry")} {formatDate(d.expiresOn, locale)}
              </p>
              <Button variant="secondary" onClick={() => setPreview(d)}>
                {t("Review file")}
              </Button>
              <ReviewForm document={d} />
            </Card>
          ))}
        </div>
      ) : (
        <EmptyState title={t("The review queue is clear")}>
          {t("Submitted documents will appear here.")}
        </EmptyState>
      )}
      <Pagination
        page={page}
        totalPages={q.data.totalPages}
        onChange={setPage}
      />
      {preview && (
        <DocumentPreview
          key={preview.id}
          document={preview}
          expert
          onClose={() => setPreview(null)}
        />
      )}
    </>
  );
}
