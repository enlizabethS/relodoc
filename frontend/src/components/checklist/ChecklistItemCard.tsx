"use client";
import { useI18n } from "@/lib/i18n/provider";
import { LegalizationMatrix } from "@/components/workspace/LegalizationMatrix";
import { useWorkspaceContext } from "@/components/workspace/WorkspaceContext";
import { useState } from "react";
import type { ChecklistItem } from "@/types/relocation";
import { useCaseActions } from "@/hooks/useCases";
import { Card } from "@/components/ui/Card";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
import { DocumentHistory } from "@/components/documents/DocumentHistory";
import { FreshnessNotice } from "./FreshnessNotice";
import { DocumentUpload } from "@/components/documents/DocumentUpload";
export function ChecklistItemCard({
  item,
  allItems,
  archived,
}: {
  item: ChecklistItem;
  allItems: ChecklistItem[];
  archived: boolean;
}) {
  const { t, locale, text } = useI18n();
  const context = useWorkspaceContext();
  const memberId = context?.workspace.legalizations.find(
    (i) => i.itemId === item.id,
  )?.memberId;
  const member = context?.workspace.members.find((m) => m.id === memberId);
  archived = archived || Boolean(member?.removedAt);
  const { complete } = useCaseActions();
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();
  return (
    <Card id={`step-${item.position}`}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg font-semibold">
          <span className="mr-3 text-brand-700">
            {String(item.position).padStart(2, "0")}
          </span>
          {text(item)}
        </h2>
        <Badge>{t(item.stepType === "ACTION" ? "Action" : "Document")}</Badge>
        <Badge>{item.required ? t("Required") : t("Optional")}</Badge>
      </div>
      <p className="mt-3 whitespace-pre-wrap text-sm leading-relaxed text-slate-600">
        {text(item, "body")}
      </p>
      <div className="mt-4 grid gap-2 rounded-xl bg-slate-50 p-4 text-sm">
        {item.knowledge?.sourceUrl && (
          <a
            href={item.knowledge.sourceUrl}
            target="_blank"
            rel="noreferrer"
            className="font-semibold text-brand-700 underline"
          >
            {t("Официальный источник ↗")}
          </a>
        )}
        {item.knowledge?.verifiedOn && (
          <p>
            {t("Проверено:")} {item.knowledge.verifiedOn}
          </p>
        )}
        <p>
          {text(item, "note") ||
            t(item.knowledge?.validityNote ?? "") ||
            t("Срок документа уточняется по официальному источнику.")}
        </p>
        {Boolean(item.knowledge?.dependsOnPositions.length) && (
          <p>
            {t("Зависит от шагов:")}{" "}
            {item.knowledge.dependsOnPositions.join(", ")}
          </p>
        )}
        {Boolean(item.unmetDependencyPositions?.length) && (
          <div
            role="note"
            className="rounded-lg bg-amber-50 p-3 text-amber-900"
          >
            <p className="font-semibold">{t("First complete:")}</p>
            <ul>
              {allItems
                .filter((v) =>
                  item.unmetDependencyPositions.includes(v.position),
                )
                .map((v) => (
                  <li key={v.id}>
                    <a className="underline" href={`#step-${v.position}`}>
                      {v.position}. {text(v)}
                    </a>
                  </li>
                ))}
            </ul>
            <p className="mt-2 text-xs">
              {t("Upload is locked until all prerequisites are complete.")}
            </p>
          </div>
        )}
      </div>
      <span id={`item-${item.id}`} />
      {member && (
        <p className="mt-3 text-sm text-brand-700">
          {t(member.displayName)} · {t(member.role)}{" "}
          {member.removedAt && t("Removed · history retained")}
        </p>
      )}
      {item.stepType === "DOCUMENT" && (
        <LegalizationMatrix itemId={item.id} disabled={archived} />
      )}
      <FreshnessNotice freshness={item.freshness} />
      {item.stepType === "ACTION" ? (
        <Button
          className="mt-5"
          variant={item.completed ? "secondary" : "primary"}
          disabled={
            archived ||
            complete.isPending ||
            item.version === null ||
            (!item.completed && Boolean(item.unmetDependencyPositions?.length))
          }
          onClick={async () => {
            if (item.version === null) return;
            setError(null);
            try {
              await complete.mutateAsync({
                id: item.id,
                caseId: context?.caseId,
                body: { completed: !item.completed, version: item.version },
              });
              toast(
                item.completed ? t("Step reopened.") : t("Step completed."),
              );
            } catch (e) {
              setError(errorMessage(e, locale));
            }
          }}
        >
          {item.completed ? t("✓ Completed · Reopen") : t("Mark complete")}
        </Button>
      ) : (
        <>
          <DocumentHistory itemId={item.id} archived={archived} />
          {!archived && !item.unmetDependencyPositions.length && (
            <DocumentUpload
              itemId={item.id}
              caseId={context?.caseId}
              expiryRequired={item.expiryRequired}
              knowledge={item.knowledge}
            />
          )}
        </>
      )}
      {error && <Alert>{t(error)}</Alert>}
    </Card>
  );
}
