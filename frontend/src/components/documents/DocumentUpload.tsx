"use client";
import { useI18n } from "@/lib/i18n/provider";
import { estimatedExpiry, type RequirementKnowledge } from "@/types/knowledge";

import { useState, useRef, type FormEvent } from "react";
import { useDocumentActions } from "@/hooks/useDocuments";
import { validateFile } from "@/lib/validators";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
export function DocumentUpload({
  itemId,
  caseId,
  expiryRequired,
  knowledge,
}: {
  itemId: string;
  caseId?: string | undefined;
  expiryRequired: boolean;
  knowledge: RequirementKnowledge;
}) {
  const { t, locale } = useI18n();
  const [expiry, setExpiry] = useState("");
  const [issued, setIssued] = useState("");
  const { upload } = useDocumentActions();
  const toast = useToast();
  const form = useRef<HTMLFormElement>(null);
  const [error, setError] = useState<string | null>(null);
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const data = new FormData(e.currentTarget);
    const file = data.get("file");
    const expiresOn = String(data.get("expiresOn") ?? "");
    setError(null);
    if (!(file instanceof File)) {
      setError(t("Choose a file."));
      return;
    }
    const invalid = validateFile(file);
    if (invalid) {
      setError(invalid);
      return;
    }
    try {
      await upload.mutateAsync({
        itemId,
        caseId,
        file,
        ...(expiresOn ? { expiresOn } : {}),
        ...(issued ? { issuedOn: issued } : {}),
      });
      form.current?.reset();
      setExpiry("");
      setIssued("");
      toast(
        t(
          "Document uploaded. Local pre-check is ready; expert review is optional.",
        ),
      );
    } catch (e) {
      setError(errorMessage(e, locale));
    }
  }
  return (
    <form
      ref={form}
      onSubmit={submit}
      className="mt-5 grid gap-4 rounded-xl bg-slate-50 p-4"
    >
      <Input
        label={t("Document file")}
        type="file"
        name="file"
        accept="application/pdf,image/jpeg,image/png,.pdf,.jpg,.jpeg,.png"
        required
        disabled={upload.isPending}
      />
      <p className="text-xs text-slate-500">
        {t(
          "PDF, JPG or PNG · Maximum 10 MiB. Files are checked on the server.",
        )}
      </p>
      {(knowledge?.validityDays || knowledge?.validityMonths) && (
        <Input
          label={t("Дата выдачи (для расчёта срока)")}
          type="date"
          value={issued}
          onChange={(e) => {
            setIssued(e.target.value);
            setExpiry(estimatedExpiry(e.target.value, knowledge));
          }}
        />
      )}
      <p className="text-xs text-slate-500">
        {knowledge?.validityDays
          ? `${knowledge.validityDays} ${t("days from issue")}`
          : knowledge?.validityMonths
            ? `${knowledge.validityMonths} ${t("calendar months from issue")}`
            : t(
                "Срок берётся из документа или правил компетентного органа.",
              )}{" "}
        {t("Проверьте рассчитанную дату перед загрузкой.")}
      </p>
      <Input
        value={expiry}
        onChange={(e) => setExpiry(e.target.value)}
        label={t(
          expiryRequired ? "Expiry date (required)" : "Expiry date (optional)",
        )}
        type="date"
        name="expiresOn"
        required={expiryRequired}
        disabled={upload.isPending}
      />
      {error && <Alert>{t(error)}</Alert>}
      <Button type="submit" disabled={upload.isPending}>
        {upload.isPending ? t("Uploading…") : t("Upload document")}
      </Button>
    </form>
  );
}
