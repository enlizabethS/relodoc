"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import { useState } from "react";
import {
  useNotifications,
  useReadNotification,
} from "@/hooks/useNotifications";
import { Card } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { EmptyState } from "@/components/ui/EmptyState";
import {
  Alert,
  Pagination,
  errorMessage,
  useToast,
} from "@/components/ui/Alert";
import { formatDate } from "@/lib/format";
import type { NotificationKind } from "@/types/notification";
const labels: Record<NotificationKind, string> = {
  EXPIRING_30_DAYS: "Document expires within 30 days",
  EXPIRING_7_DAYS: "Document expires within 7 days",
  EXPIRED: "Document expired",
  DOCUMENT_UNDER_REVIEW: "Document submitted for review",
  DOCUMENT_APPROVED: "Document approved",
  DOCUMENT_REJECTED: "Document rejected — view the expert’s comment",
};
export function NotificationList() {
  const { t, locale } = useI18n();
  const [page, setPage] = useState(0);
  const q = useNotifications({ page, size: 20 });
  const read = useReadNotification();
  const toast = useToast();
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
        <ul className="grid gap-4">
          {q.data.content.map((n) => (
            <li key={n.id}>
              <Card
                className={
                  n.readAt ? "opacity-75" : "border-l-4 border-l-brand-500"
                }
              >
                <div className="flex flex-wrap justify-between gap-4">
                  <div>
                    <p className="font-semibold">{t(labels[n.kind])}</p>
                    <p className="my-2 text-sm text-slate-500">
                      {formatDate(n.createdAt, locale)}
                      {n.expiresOn
                        ? ` ${t("· Expiry")}{" "} ${formatDate(n.expiresOn, locale)}`
                        : ""}
                    </p>
                    <Link
                      className="text-sm font-semibold text-brand-700 underline"
                      href="/documents"
                    >
                      {t("Open documents")}
                    </Link>
                  </div>
                  {!n.readAt && (
                    <Button
                      variant="secondary"
                      disabled={read.isPending}
                      onClick={async () => {
                        try {
                          await read.mutateAsync(n.id);
                          toast(t("Notification marked as read."));
                        } catch (e) {
                          toast(errorMessage(e, locale));
                        }
                      }}
                    >
                      {t("Mark as read")}
                    </Button>
                  )}
                </div>
              </Card>
            </li>
          ))}
        </ul>
      ) : (
        <EmptyState title={t("You’re all caught up")}>
          {t("Document updates and expiry reminders will appear here.")}
        </EmptyState>
      )}
      <Pagination
        page={page}
        totalPages={q.data.totalPages}
        onChange={setPage}
      />
    </>
  );
}
