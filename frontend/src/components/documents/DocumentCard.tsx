"use client";
import { useI18n } from "@/lib/i18n/provider";
import { PreCheckPanel } from "@/components/preparation/PreCheckPanel";
import { useState } from "react";
import type { RelocationDocument } from "@/types/document";
import { useDocumentActions, documentContent } from "@/hooks/useDocuments";
import { ReviewStatusBadge } from "./ReviewStatusBadge";
import { DocumentPreview } from "./DocumentPreview";
import { Button } from "@/components/ui/Button";
import { Dialog } from "@/components/ui/Dialog";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
import { formatDate, formatBytes } from "@/lib/format";
export function DocumentCard({
  document: doc,
  readOnly = false,
  historical = false,
}: {
  document: RelocationDocument;
  readOnly?: boolean;
  historical?: boolean;
}) {
  const { t, locale } = useI18n();
  const [preview, setPreview] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const { submit, remove } = useDocumentActions();
  const toast = useToast();
  return (
    <article className="mt-4 rounded-xl border border-slate-200 bg-white p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h3 className="min-w-0 break-all font-semibold">
          {doc.originalFilename}{" "}
          <span className="ml-2 text-sm text-brand-700">
            {t("Version prefix")}
            {doc.uploadRevision}
          </span>
        </h3>
        <ReviewStatusBadge status={doc.status} />
      </div>
      <p className="my-3 text-xs text-slate-500">
        {formatBytes(doc.sizeBytes, locale)}
        {t("· Expires")} {formatDate(doc.expiresOn, locale)}
      </p>
      <PreCheckPanel documentId={doc.id} readOnly={readOnly} />
      <div className="flex flex-wrap gap-2">
        <Button variant="secondary" onClick={() => setPreview(true)}>
          {t("Preview")}
        </Button>
        <Button
          variant="secondary"
          disabled={downloading}
          onClick={async () => {
            setDownloading(true);
            setError(null);
            try {
              const blob = await documentContent(doc.id, false, true);
              const url = URL.createObjectURL(blob);
              const a = window.document.createElement("a");
              a.href = url;
              a.download = doc.originalFilename;
              a.click();
              setTimeout(() => URL.revokeObjectURL(url), 1000);
            } catch (e) {
              setError(errorMessage(e, locale));
            } finally {
              setDownloading(false);
            }
          }}
        >
          {t("Download")}
        </Button>
        {!readOnly && !historical && doc.status === "DRAFT" && (
          <Button
            disabled={submit.isPending}
            onClick={async () => {
              setError(null);
              try {
                await submit.mutateAsync(doc.id);
                toast(t("Document submitted for review."));
              } catch (e) {
                setError(errorMessage(e, locale));
              }
            }}
          >
            {t("Request expert review")}
          </Button>
        )}
        {!readOnly && (
          <Button
            variant="secondary"
            disabled={remove.isPending || submit.isPending}
            onClick={() => setConfirm(true)}
          >
            {t("Delete")}
          </Button>
        )}
      </div>
      {doc.status === "REJECTED" && (
        <p className="mt-4 text-sm text-red-800">
          {t(
            "Upload a corrected copy. Expert review can be requested again if you want it.",
          )}
        </p>
      )}
      {doc.reviews.length > 0 && (
        <details className="mt-4 text-sm">
          <summary className="cursor-pointer font-semibold">
            {t("Review history (")}
            {doc.reviews.length})
          </summary>
          <ol className="mt-3 grid gap-3">
            {doc.reviews.map((review) => (
              <li className="rounded-lg bg-slate-50 p-3" key={review.id}>
                <strong>
                  {review.decision === "APPROVED"
                    ? t("Approved")
                    : t("Rejected")}
                </strong>
                <span className="ml-3 text-xs text-slate-500">
                  {formatDate(review.createdAt, locale)} {t("· version")}
                  {review.documentVersion}
                </span>
                {review.comment && (
                  <p className="mt-2 whitespace-pre-wrap">
                    {t(review.comment ?? "")}
                  </p>
                )}
              </li>
            ))}
          </ol>
        </details>
      )}
      {error && <Alert>{t(error)}</Alert>}
      {preview && (
        <DocumentPreview document={doc} onClose={() => setPreview(false)} />
      )}
      {confirm && (
        <Dialog
          title={t("Delete document?")}
          onClose={() => {
            if (!remove.isPending) setConfirm(false);
          }}
        >
          <p className="mb-5">
            {t(
              "This copy and its review history will no longer be available in your workspace.",
            )}
          </p>
          <Button
            variant="danger"
            disabled={remove.isPending}
            onClick={async () => {
              setError(null);
              try {
                await remove.mutateAsync(doc.id);
                toast(t("Document deleted."));
                setConfirm(false);
              } catch (e) {
                setError(errorMessage(e, locale));
                setConfirm(false);
              }
            }}
          >
            {t("Delete document")}
          </Button>
        </Dialog>
      )}
    </article>
  );
}
