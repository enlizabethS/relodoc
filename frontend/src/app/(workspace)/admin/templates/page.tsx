"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import { useState } from "react";
import { RequireAuth } from "@/components/auth/AuthProvider";
import { useTemplates } from "@/hooks/useTemplates";
import { Card } from "@/components/ui/Card";
import { Badge } from "@/components/ui/Badge";
import { Skeleton } from "@/components/ui/Skeleton";
import { EmptyState } from "@/components/ui/EmptyState";
import { Alert, Pagination, errorMessage } from "@/components/ui/Alert";
export default function Templates() {
  return (
    <RequireAuth role="ADMIN">
      <List />
    </RequireAuth>
  );
}
function List() {
  const { t, locale, text } = useI18n();
  const [page, setPage] = useState(0);
  const q = useTemplates({ page, size: 12 }, true);
  return (
    <>
      <div className="mb-8 flex flex-wrap justify-between gap-4">
        <h1 className="page-title">{t("Requirement templates")}</h1>
        <Link className="button button-primary" href="/admin/templates/new">
          {t("+ Create template")}
        </Link>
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
              {q.data.content.map((template) => (
                <Card key={template.id}>
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <p className="eyebrow">{template.countryCode}</p>
                      <Link
                        className="mt-3 block text-xl font-semibold hover:underline"
                        href={`/admin/templates/${template.id}`}
                      >
                        {text(template)}
                      </Link>
                    </div>
                    <Badge tone={template.published ? "success" : "neutral"}>
                      {template.archivedAt
                        ? t("Archived")
                        : template.published
                          ? t("Published")
                          : t("Draft")}
                    </Badge>
                  </div>
                  <p className="mt-4 whitespace-pre-wrap text-sm text-slate-500">
                    {text(template, "body")}
                  </p>
                  <p className="mt-4 text-xs text-slate-500">
                    {template.items.length} {t("requirements · Version")}
                    {template.version}
                  </p>
                </Card>
              ))}
            </div>
          ) : (
            <EmptyState title={t("No templates yet")}>
              {t(
                "Create a country template to help users start their checklist.",
              )}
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
