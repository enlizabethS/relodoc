"use client";
import { useI18n } from "@/lib/i18n/provider";
import { useState, type FormEvent } from "react";
import type { RelocationDocument, ReviewDecision } from "@/types/document";
import { useDocumentActions } from "@/hooks/useDocuments";
import { reviewSchema } from "@/lib/validators";
import { Select } from "@/components/ui/Select";
import { Textarea } from "@/components/ui/Textarea";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
export function ReviewForm({
  document: doc,
}: {
  document: RelocationDocument;
}) {
  const { t, locale } = useI18n();
  const [decision, setDecision] = useState<ReviewDecision>("APPROVED");
  const [comment, setComment] = useState("");
  const [error, setError] = useState<string | null>(null);
  const { review } = useDocumentActions();
  const toast = useToast();
  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      const body = reviewSchema.parse({
        decision,
        comment: comment.trim() || null,
        version: doc.version,
      });
      await review.mutateAsync({ id: doc.id, body });
      toast(
        decision === "APPROVED"
          ? t("Document approved.")
          : t("Document rejected with feedback."),
      );
    } catch (e) {
      setError(errorMessage(e, locale));
    }
  }
  return (
    <form onSubmit={submit} className="mt-5 grid gap-4">
      <Select
        label={t("Decision")}
        value={decision}
        onChange={(e) => setDecision(e.target.value as ReviewDecision)}
        disabled={review.isPending}
      >
        <option value="APPROVED">{t("Approve")}</option>
        <option value="REJECTED">{t("Reject")}</option>
      </Select>
      <Textarea
        label={
          decision === "REJECTED"
            ? t("Reason for rejection (required)")
            : t("Comment (optional)")
        }
        value={comment}
        onChange={(e) => setComment(e.target.value)}
        required={decision === "REJECTED"}
        maxLength={2000}
        rows={3}
        disabled={review.isPending}
      />
      {error && <Alert>{t(error)}</Alert>}
      <Button type="submit" disabled={review.isPending || doc.version === null}>
        {review.isPending ? t("Saving decision…") : t("Save decision")}
      </Button>
    </form>
  );
}
