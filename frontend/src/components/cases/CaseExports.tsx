"use client";
import { useState } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { apiResponse } from "@/lib/api/http-client";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage } from "@/components/ui/Alert";
export function CaseExports({ caseId }: { caseId: string }) {
  const { t, locale } = useI18n();
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  async function download(kind: "pdf" | "zip", expertOnly = false) {
    setError(null);
    setBusy(kind);
    try {
      const path =
        `/cases/${encodeURIComponent(caseId)}/export/` +
        (kind === "pdf"
          ? `prepared-inventory.pdf?lang=${locale}`
          : expertOnly
            ? "documents.zip"
            : "prepared-documents.zip");
      const response = await apiResponse(path);
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      try {
        const a = document.createElement("a");
        a.href = url;
        a.download = `Relodoc_${caseId}_${locale}.${kind}`;
        a.click();
      } finally {
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      }
    } catch (e) {
      setError(errorMessage(e, locale));
    } finally {
      setBusy(null);
    }
  }
  return (
    <div className="my-5">
      <div className="flex flex-wrap gap-3">
        <Button
          variant="secondary"
          disabled={busy !== null}
          onClick={() => void download("pdf")}
        >
          {busy === "pdf"
            ? t("Preparing export…")
            : t("Download inventory (PDF)")}
        </Button>
        <Button
          variant="secondary"
          disabled={busy !== null}
          onClick={() => void download("zip")}
        >
          {busy === "zip"
            ? t("Preparing export…")
            : t("Download current files (ZIP)")}
        </Button>
      </div>
      <p className="mt-2 text-xs text-slate-500">
        {t(
          "ZIP contains current self-prepared files valid for filing. Expert approval is not required. Up to 100 files and 25 MiB.",
        )}
      </p>
      <Button
        variant="secondary"
        className="mt-3"
        disabled={busy !== null}
        onClick={() => void download("zip", true)}
      >
        {t("Download expert-approved files only")}
      </Button>
      {error && <Alert>{t(error)}</Alert>}
    </div>
  );
}
