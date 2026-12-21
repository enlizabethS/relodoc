"use client";
import { useI18n } from "@/lib/i18n/provider";
import { useState } from "react";
import type { RelocationCase } from "@/types/relocation";
import { useCaseActions } from "@/hooks/useCases";
import { DualProgress } from "@/components/preparation/DualProgress";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { CaseExports } from "./CaseExports";
import { formatDate } from "@/lib/format";
import { Dialog } from "@/components/ui/Dialog";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
export function CaseHeader({ item }: { item: RelocationCase }) {
  const { t, locale } = useI18n();
  const { update } = useCaseActions();
  const toast = useToast();
  const [planned, setPlanned] = useState(item.targetSubmissionDate ?? "");
  const [edit, setEdit] = useState(false);
  const [title, setTitle] = useState(item.title);
  const [error, setError] = useState<string | null>(null);
  return (
    <section className="mb-8">
      <p className="eyebrow">
        {item.countryCode} · {t(item.status)}
      </p>
      <div className="my-3 flex flex-wrap items-center justify-between gap-4">
        <h1 className="page-title">{t(item.title)}</h1>
        <Button
          variant="secondary"
          onClick={() => {
            setTitle(item.title);
            setPlanned(item.targetSubmissionDate ?? "");
            setError(null);
            setEdit(true);
          }}
        >
          {t("Manage case")}
        </Button>
      </div>
      <p className="text-sm text-slate-500">
        {item.routeLocalization?.[locale]?.title}
      </p>
      <CaseExports caseId={item.id} />
      <div className="max-w-lg">
        <DualProgress
          self={item.selfPreparedPercent ?? item.readiness}
          expert={item.expertReviewedPercent ?? 0}
        />
        {item.targetSubmissionDate && (
          <p className="mt-3 text-sm text-slate-500">
            {t("Плановая подача:")}{" "}
            {formatDate(item.targetSubmissionDate, locale)} ·{" "}
            {t("Days until submission")}:{" "}
            {item.items[0]?.freshness?.daysUntilSubmission ?? "-"}
          </p>
        )}
      </div>
      {edit && (
        <Dialog
          title={t("Manage case")}
          onClose={() => {
            if (!update.isPending) setEdit(false);
          }}
        >
          <form
            className="grid gap-5"
            onSubmit={async (e) => {
              e.preventDefault();
              if (item.version === null) return;
              setError(null);
              try {
                await update.mutateAsync({
                  id: item.id,
                  body: {
                    title: title.trim(),
                    status: item.status,
                    version: item.version,
                    targetSubmissionDate: planned || null,
                  },
                });
                toast(t("Case updated."));
                setEdit(false);
              } catch (e) {
                setError(errorMessage(e, locale));
              }
            }}
          >
            <Input
              label={t("Title")}
              value={title}
              required
              maxLength={160}
              onChange={(e) => setTitle(e.target.value)}
            />
            <Input
              label={t("Planned authority submission date")}
              type="date"
              value={planned}
              onChange={(e) => setPlanned(e.target.value)}
            />
            <p className="text-sm text-slate-500">
              {t(
                "Сравниваем эту дату со сроками документов. Это не запись в ведомство.",
              )}
            </p>
            {error && <Alert>{t(error)}</Alert>}
            <Button
              type="submit"
              disabled={
                update.isPending || !title.trim() || item.version === null
              }
            >
              {t("Save title")}
            </Button>
            <Button
              variant="secondary"
              disabled={update.isPending || item.version === null}
              onClick={async () => {
                if (item.version === null) return;
                setError(null);
                try {
                  await update.mutateAsync({
                    id: item.id,
                    body: {
                      title: item.title,
                      status: item.status === "ACTIVE" ? "ARCHIVED" : "ACTIVE",
                      version: item.version,
                      targetSubmissionDate: planned || null,
                    },
                  });
                  toast(
                    item.status === "ACTIVE"
                      ? t("Case archived.")
                      : t("Case restored."),
                  );
                  setEdit(false);
                } catch (e) {
                  setError(errorMessage(e, locale));
                }
              }}
            >
              {item.status === "ACTIVE" ? t("Archive case") : t("Restore case")}
            </Button>
          </form>
        </Dialog>
      )}
    </section>
  );
}
