"use client";
import { useState, useEffect } from "react";
import Image from "next/image";
import { useQuery } from "@tanstack/react-query";
import { LanguageSwitcher, useI18n } from "@/lib/i18n/provider";
import type { SharedCase, SharedFile } from "@/types/workspace";
import { CaseTimeline } from "./CaseTimeline";
import { LegalizationReadout } from "./LegalizationMatrix";
import { DualProgress } from "@/components/preparation/DualProgress";
import { Alert } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { Dialog } from "@/components/ui/Dialog";
import { FreshnessNotice } from "@/components/checklist/FreshnessNotice";
import { formatDate, formatBytes } from "@/lib/format";
function contentUrl(token: string, id: string, download = false) {
  return `/api/shared/${encodeURIComponent(token)}/documents/${id}/content?download=${download}`;
}
export function GuestCase({ token }: { token: string }) {
  const { t, locale, text } = useI18n();
  const [preview, setPreview] = useState<SharedFile | null>(null);
  const q = useQuery({
    queryKey: ["shared-case", token],
    queryFn: async ({ signal }) => {
      const response = await fetch(`/api/shared/${encodeURIComponent(token)}`, {
        cache: "no-store",
        credentials: "omit",
        redirect: "error",
        signal,
      });
      if (!response.ok)
        throw new Error(
          response.status === 404
            ? "This guest link is invalid, expired or revoked."
            : "Guest access is temporarily unavailable.",
        );
      return (await response.json()) as SharedCase;
    },
    gcTime: 0,
    staleTime: 0,
    retry: false,
    refetchInterval: 30000,
  });
  return (
    <main className="mx-auto max-w-5xl px-4 py-8">
      <header className="mb-6 flex items-center justify-between gap-4">
        <span className="text-xl font-bold text-brand-800">Relodoc</span>
        <LanguageSwitcher />
      </header>
      <p className="mb-5 rounded-xl bg-amber-50 p-4 text-sm">
        {t("Guest view · strictly read-only")}
      </p>
      {q.isPending ? (
        <Skeleton />
      ) : q.isError ? (
        <Alert retry={() => void q.refetch()}>{t(q.error.message)}</Alert>
      ) : (
        <>
          <h1 className="page-title break-words">
            {t(q.data.relocationCase.title)}
          </h1>
          <p className="my-3 text-slate-600">
            {q.data.relocationCase.routeLocalization[locale].title}
          </p>
          <p className="my-3 text-sm text-slate-500">
            {t("Guest access expires")}:{" "}
            {new Date(q.data.expiresAt).toLocaleString(
              locale === "ru" ? "ru-RU" : "en-GB",
            )}
          </p>
          <DualProgress
            self={q.data.selfPreparedPercent}
            expert={q.data.expertReviewedPercent}
          />
          <section className="mt-5 rounded-xl border p-4">
            <h2 className="font-semibold">{t("Family members")}</h2>
            <ul>
              {q.data.workspace.members.map((m) => (
                <li className="break-words" key={m.id}>
                  {t(m.displayName)} · {t(m.role)}{" "}
                  {m.removedAt && t("Removed · history retained")}
                </li>
              ))}
            </ul>
          </section>
          <CaseTimeline timeline={q.data.workspace.timeline} />
          <div className="grid gap-5">
            {q.data.relocationCase.items.map((item) => {
              const legal = q.data.workspace.legalizations.find(
                (i) => i.itemId === item.id,
              );
              const member = q.data.workspace.members.find(
                (m) => m.id === legal?.memberId,
              );
              const files = q.data.documents.filter(
                (d) => d.checklistItemId === item.id,
              );
              return (
                <article
                  id={`item-${item.id}`}
                  key={item.id}
                  className="rounded-2xl border bg-white p-5"
                >
                  <p className="text-xs text-slate-500">
                    {t("Phase")} {item.phase}
                  </p>
                  <h2 className="mt-2 text-lg font-semibold">
                    {item.position}. {text(item)}
                  </h2>
                  <p className="my-3 whitespace-pre-wrap text-sm text-slate-600">
                    {text(item, "body")}
                  </p>
                  <p className="font-medium text-brand-700">
                    {t(item.completed ? "Completed" : "Pending")}
                  </p>
                  {member && (
                    <p className="my-2 text-sm text-brand-700">
                      {t(member.displayName)} · {t(member.role)}{" "}
                      {member.removedAt && t("Removed · history retained")}
                    </p>
                  )}
                  {legal && <LegalizationReadout item={legal} />}
                  <FreshnessNotice freshness={item.freshness} />
                  {files.map((file) => (
                    <section
                      className="mt-4 rounded-xl border p-4"
                      key={file.id}
                    >
                      <h3 className="break-all font-semibold">
                        {file.originalFilename} · {t("Version prefix")}
                        {file.uploadRevision}
                      </h3>
                      <p className="my-2 text-sm">
                        {t(file.status)} · {formatBytes(file.sizeBytes, locale)}{" "}
                        · {t("Expires")}: {formatDate(file.expiresOn, locale)}
                      </p>
                      <div className="flex flex-wrap gap-3">
                        <Button
                          variant="secondary"
                          onClick={() => setPreview(file)}
                        >
                          {t("Preview")}
                        </Button>
                        <GuestDownload token={token} file={file} />
                      </div>
                      {file.reviews.map((review, index) => (
                        <p
                          key={index}
                          className="mt-3 whitespace-pre-wrap break-words rounded-lg bg-slate-50 p-3 text-sm"
                        >
                          {t(review.decision)} · {t(review.comment ?? "")}
                        </p>
                      ))}
                    </section>
                  ))}
                </article>
              );
            })}
          </div>
        </>
      )}
      {preview && !q.isError && (
        <GuestPreview
          key={preview.id}
          file={preview}
          token={token}
          onClose={() => setPreview(null)}
        />
      )}
    </main>
  );
}
function GuestPreview({
  file,
  token,
  onClose,
}: {
  file: SharedFile;
  token: string;
  onClose: () => void;
}) {
  const { t } = useI18n();
  const [state, setState] = useState<{ url: string | null; error: boolean }>({
    url: null,
    error: false,
  });
  useEffect(() => {
    const abort = new AbortController();
    let url: string | null = null;
    void fetch(contentUrl(token, file.id), {
      cache: "no-store",
      credentials: "omit",
      redirect: "error",
      signal: abort.signal,
    })
      .then(async (response) => {
        if (!response.ok) throw new Error();
        return response.blob();
      })
      .then((blob) => {
        if (!abort.signal.aborted) {
          url = URL.createObjectURL(blob);
          setState({ url, error: false });
        }
      })
      .catch(() => {
        if (!abort.signal.aborted) setState({ url: null, error: true });
      });
    return () => {
      abort.abort();
      if (url) URL.revokeObjectURL(url);
    };
  }, [token, file.id]);
  return (
    <Dialog title={file.originalFilename} onClose={onClose}>
      {state.error ? (
        <Alert>{t("This guest link is invalid, expired or revoked.")}</Alert>
      ) : !state.url ? (
        <Skeleton />
      ) : file.contentType === "application/pdf" ? (
        <iframe
          src={state.url}
          title={t("PDF document preview")}
          referrerPolicy="no-referrer"
          className="h-[65vh] w-full rounded-lg"
        />
      ) : (
        <Image
          unoptimized
          width={1200}
          height={1600}
          src={state.url}
          alt={file.originalFilename}
          className="max-h-[65vh] max-w-full object-contain"
        />
      )}
    </Dialog>
  );
}

function GuestDownload({ token, file }: { token: string; file: SharedFile }) {
  const { t } = useI18n();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(false);
  return (
    <>
      <Button
        variant="secondary"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setError(false);
          let url: string | null = null;
          try {
            const response = await fetch(contentUrl(token, file.id, true), {
              cache: "no-store",
              credentials: "omit",
              redirect: "error",
            });
            if (!response.ok) throw new Error();
            url = URL.createObjectURL(await response.blob());
            const a = document.createElement("a");
            a.href = url;
            a.download = file.originalFilename;
            document.body.append(a);
            a.click();
            a.remove();
            const finished = url;
            setTimeout(() => URL.revokeObjectURL(finished), 1000);
            url = null;
          } catch {
            setError(true);
          } finally {
            if (url) URL.revokeObjectURL(url);
            setBusy(false);
          }
        }}
      >
        {t(busy ? "Downloading…" : "Download")}
      </Button>
      {error && (
        <Alert>{t("This guest link is invalid, expired or revoked.")}</Alert>
      )}
    </>
  );
}
