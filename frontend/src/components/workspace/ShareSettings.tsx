"use client";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/http-client";
import { useI18n } from "@/lib/i18n/provider";
import type { ShareLink } from "@/types/workspace";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { Alert, errorMessage } from "@/components/ui/Alert";
export function ShareSettings({
  caseId,
  archived,
}: {
  caseId: string;
  archived: boolean;
}) {
  const { t, locale } = useI18n();
  const client = useQueryClient();
  const key = ["case-shares", caseId];
  const q = useQuery({
    queryKey: key,
    queryFn: () => api<ShareLink[]>(`/cases/${caseId}/shares`),
  });
  const [hours, setHours] = useState("24");
  const [url, setUrl] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [consent, setConsent] = useState(false);
  return (
    <details className="my-6 rounded-2xl border bg-white p-5">
      <summary className="cursor-pointer text-lg font-semibold">
        {t("Read-only guest access")}
      </summary>
      <p className="my-4 text-sm text-slate-600">
        {t(
          "Anyone with this link can read the entire case, family names, expert comments and current files of every status, including rejected copies. Share only with a trusted recipient. Revocation blocks new requests but cannot recall downloaded files.",
        )}
      </p>
      <form
        className="grid gap-4"
        onSubmit={async (e) => {
          e.preventDefault();
          if (!consent) return;
          setBusy(true);
          setError(null);
          setUrl("");
          try {
            const created = await api<{ link: ShareLink; token: string }>(
              `/cases/${caseId}/shares`,
              { method: "POST", json: { hours: Number(hours) } },
            );
            setUrl(`${location.origin}/shared/${created.token}`);
            await client.invalidateQueries({ queryKey: key });
          } catch (e) {
            setError(errorMessage(e, locale));
          } finally {
            setBusy(false);
          }
        }}
      >
        <Input
          type="number"
          min={1}
          max={720}
          step={1}
          label={t("Link lifetime in hours (1–720)")}
          required
          value={hours}
          onChange={(e) => setHours(e.target.value)}
        />
        <label className="flex gap-3 text-sm">
          <input
            type="checkbox"
            checked={consent}
            onChange={(e) => setConsent(e.target.checked)}
          />
          {t("I agree to share these case details and documents.")}
        </label>
        <Button type="submit" disabled={archived || busy || !consent}>
          {t("Create guest link")}
        </Button>
      </form>
      {url && (
        <div className="mt-4 grid gap-3">
          <Input
            label={t("Copy this private link now; it is displayed only once.")}
            value={url}
            readOnly
            onFocus={(e) => e.target.select()}
          />
          <Button
            variant="secondary"
            onClick={async () => {
              try {
                await navigator.clipboard.writeText(url);
              } catch {
                setError(t("Select and copy the link manually."));
              }
            }}
          >
            {t("Copy link")}
          </Button>
        </div>
      )}
      {q.isPending && <p role="status">{t("Loading…")}</p>}
      {q.isError && (
        <Alert retry={() => void q.refetch()}>
          {errorMessage(q.error, locale)}
        </Alert>
      )}
      <ul className="mt-5 grid gap-3">
        {q.data?.map((link) => (
          <li
            className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 p-3 text-sm"
            key={link.id}
          >
            <span>
              {t("Expires")}:{" "}
              {new Date(link.expiresAt).toLocaleString(
                locale === "ru" ? "ru-RU" : "en-GB",
              )}{" "}
              · {t(link.revokedAt ? "Revoked" : "Issued link")}
            </span>
            {!link.revokedAt && (
              <Button
                variant="secondary"
                disabled={busy}
                onClick={async () => {
                  setBusy(true);
                  setError(null);
                  try {
                    await api<void>(`/cases/${caseId}/shares/${link.id}`, {
                      method: "DELETE",
                    });
                    setUrl("");
                    await client.invalidateQueries({ queryKey: key });
                  } catch (e) {
                    setError(errorMessage(e, locale));
                  } finally {
                    setBusy(false);
                  }
                }}
              >
                {t("Revoke link")}
              </Button>
            )}
          </li>
        ))}
      </ul>
      {error && <Alert>{error}</Alert>}
    </details>
  );
}
