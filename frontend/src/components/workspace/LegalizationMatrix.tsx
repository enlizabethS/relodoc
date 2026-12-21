"use client";
import { useState } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { useWorkspaceContext } from "./WorkspaceContext";
import { useWorkspaceActions } from "@/hooks/useCaseWorkspace";
import { Alert, errorMessage } from "@/components/ui/Alert";
import type { Legalization } from "@/types/workspace";
export function LegalizationReadout({ item }: { item: Legalization }) {
  const { t, locale } = useI18n();
  return (
    <div className="my-3 rounded-xl bg-slate-50 p-4 text-sm">
      <p>
        {t("Apostille")}:{" "}
        {t(
          !item.requiresApostille
            ? "Not required by this plan"
            : item.apostilleDone
              ? "Completed"
              : "Pending",
        )}
      </p>
      <p>
        {t("Translation")}:{" "}
        {t(
          !item.requiresTranslation
            ? "Not required by this plan"
            : item.translationDone
              ? "Completed"
              : "Pending",
        )}
      </p>
      {item.requiresTranslation && (
        <p className="mt-2 text-slate-600">
          {locale === "ru" ? item.translationHintRu : item.translationHintEn}
        </p>
      )}
    </div>
  );
}
export function LegalizationMatrix({
  itemId,
  disabled,
}: {
  itemId: string;
  disabled: boolean;
}) {
  const context = useWorkspaceContext();
  if (!context) return null;
  const item = context.workspace.legalizations.find((i) => i.itemId === itemId);
  if (!item || (!item.requiresApostille && !item.requiresTranslation))
    return null;
  return <Editor item={item} caseId={context.caseId} disabled={disabled} />;
}
function Editor({
  item,
  caseId,
  disabled,
}: {
  item: Legalization;
  caseId: string;
  disabled: boolean;
}) {
  const { t, locale } = useI18n();
  const { legal } = useWorkspaceActions(caseId);
  const [error, setError] = useState<string | null>(null);
  const [draft, setDraft] = useState<{
    apostilleDone: boolean;
    translationDone: boolean;
  } | null>(null);
  async function save(
    key: "apostilleDone" | "translationDone",
    value: boolean,
  ) {
    if (item.version === null) return;
    setError(null);
    setDraft({
      apostilleDone: item.apostilleDone,
      translationDone: item.translationDone,
      [key]: value,
    });
    try {
      await legal.mutateAsync({
        itemId: item.itemId,
        version: item.version,
        apostilleDone: item.apostilleDone,
        translationDone: item.translationDone,
        [key]: value,
      });
    } catch (e) {
      setError(errorMessage(e, locale));
    } finally {
      setDraft(null);
    }
  }
  return (
    <fieldset
      disabled={disabled || legal.isPending || item.version === null}
      className="my-4 grid gap-3 rounded-xl border p-4 text-sm"
    >
      <legend className="px-2 font-semibold">
        {t("Legalisation and translation")}
      </legend>
      {item.requiresApostille && (
        <label className="flex gap-3">
          <input
            type="checkbox"
            checked={draft?.apostilleDone ?? item.apostilleDone}
            onChange={(e) => void save("apostilleDone", e.target.checked)}
          />
          {t("Apostille completed")}
        </label>
      )}
      {item.requiresTranslation && (
        <label className="flex gap-3">
          <input
            type="checkbox"
            checked={draft?.translationDone ?? item.translationDone}
            onChange={(e) => void save("translationDone", e.target.checked)}
          />
          {t("Translation completed")}
        </label>
      )}
      {item.requiresTranslation && (
        <p className="text-slate-600">
          {locale === "ru" ? item.translationHintRu : item.translationHintEn}
        </p>
      )}
      <p className="text-xs text-slate-500">
        {t(
          "These are personal preparation marks, not an expert approval. Exemptions and the legalisation method depend on the issuing country and authority.",
        )}
      </p>
      {error && <Alert>{error}</Alert>}
    </fieldset>
  );
}
