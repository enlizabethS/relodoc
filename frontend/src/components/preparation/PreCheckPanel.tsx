"use client";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/http-client";
import { useI18n } from "@/lib/i18n/provider";
import type { PreCheckView } from "@/types/preparation";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage } from "@/components/ui/Alert";
import { queryKeys } from "@/lib/api/query-keys";
export function PreCheckPanel({
  documentId,
  readOnly = false,
}: {
  documentId: string;
  readOnly?: boolean;
}) {
  const { t, locale } = useI18n();
  const client = useQueryClient();
  const key = ["pre-check", documentId];
  const q = useQuery({
    queryKey: key,
    queryFn: () => api<PreCheckView>(`/documents/${documentId}/pre-check`),
  });
  const [consent, setConsent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  async function run(cloud: boolean) {
    setBusy(true);
    setError(null);
    try {
      const result = await api<PreCheckView>(
        `/documents/${documentId}/pre-check`,
        { method: "POST", json: { allowCloudAnalysis: cloud } },
      );
      client.setQueryData(key, result);
      await Promise.all([
        client.invalidateQueries({ queryKey: queryKeys.documents }),
        client.invalidateQueries({ queryKey: queryKeys.cases }),
        client.invalidateQueries({ queryKey: queryKeys.dashboard }),
      ]);
    } catch (e) {
      setError(errorMessage(e, locale));
    } finally {
      setBusy(false);
    }
  }
  return (
    <section className="my-4 rounded-xl border border-emerald-200 bg-emerald-50/50 p-4">
      <h4 className="font-semibold">{t("AI Pre-Check")}</h4>
      <p className="my-2 text-xs text-slate-600">
        {t(
          "Local rules and PDF text analysis run without an API key. Image OCR and authenticity verification are not included.",
        )}
      </p>
      {q.isPending ? (
        <p role="status">{t("Loading…")}</p>
      ) : q.isError ? (
        <Alert retry={() => void q.refetch()}>
          {errorMessage(q.error, locale)}
        </Alert>
      ) : q.data.report ? (
        <>
          <p className="text-sm font-semibold">
            {t(q.data.report.engine)} · {t(q.data.report.status)}
          </p>
          <ul className="mt-3 grid gap-2 text-sm">
            {q.data.report.findings.map((f, index) => (
              <li
                className={
                  f.severity === "FAIL"
                    ? "text-red-800"
                    : f.severity === "WARN"
                      ? "text-amber-900"
                      : "text-slate-700"
                }
                key={f.code + index}
              >
                {locale === "ru" ? f.ru : f.en}
              </li>
            ))}
          </ul>
        </>
      ) : (
        <p className="text-sm">
          {t("This older upload has no stored pre-check yet.")}
        </p>
      )}
      {!readOnly && (
        <div className="mt-4 grid gap-3">
          <Button
            variant="secondary"
            disabled={busy}
            onClick={() => void run(false)}
          >
            {t("Run local pre-check")}
          </Button>
          {q.data?.cloudAvailable && (
            <>
              <label className="flex gap-3 text-xs">
                <input
                  type="checkbox"
                  checked={consent}
                  onChange={(e) => setConsent(e.target.checked)}
                />
                {t(
                  "I consent to send up to 12,000 characters of extracted document text, which may contain personal data, to OpenAI. File bytes and share tokens are not sent.",
                )}
              </label>
              <Button
                disabled={busy || !consent}
                onClick={() => void run(true)}
              >
                {t("Run optional cloud analysis")}
              </Button>
            </>
          )}
        </div>
      )}
      {error && <Alert>{error}</Alert>}
    </section>
  );
}
