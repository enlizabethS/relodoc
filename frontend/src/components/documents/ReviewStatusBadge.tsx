"use client";
import { useI18n } from "@/lib/i18n/provider";
import type { DocumentStatus } from "@/types/document";
import { Badge } from "@/components/ui/Badge";
export const statusLabels: Record<DocumentStatus, string> = {
  DRAFT: "Draft",
  UNDER_REVIEW: "Under review",
  APPROVED: "Approved",
  REJECTED: "Rejected",
};
export function ReviewStatusBadge({ status }: { status: DocumentStatus }) {
  const { t } = useI18n();
  return (
    <Badge
      tone={
        status === "APPROVED"
          ? "success"
          : status === "REJECTED"
            ? "danger"
            : status === "UNDER_REVIEW"
              ? "warning"
              : "neutral"
      }
    >
      {t(statusLabels[status])}
    </Badge>
  );
}
