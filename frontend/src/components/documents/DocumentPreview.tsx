"use client";
import { useI18n } from "@/lib/i18n/provider";
import Image from "next/image";
import { useEffect, useState } from "react";
import { documentContent } from "@/hooks/useDocuments";
import { Dialog } from "@/components/ui/Dialog";
import { Alert, errorMessage } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
import type { RelocationDocument } from "@/types/document";
export function DocumentPreview({
  document: doc,
  expert = false,
  onClose,
}: {
  document: RelocationDocument;
  expert?: boolean;
  onClose: () => void;
}) {
  const { t, locale } = useI18n();
  const [state, setState] = useState<{
    url: string | null;
    error: string | null;
  }>({ url: null, error: null });
  useEffect(() => {
    let active = true;
    let url: string | undefined;
    void documentContent(doc.id, expert)
      .then((blob) => {
        if (!active) return;
        url = URL.createObjectURL(blob);
        setState({ url, error: null });
      })
      .catch((e) => {
        if (active) setState({ url: null, error: errorMessage(e, locale) });
      });
    return () => {
      active = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [doc.id, expert, locale]);
  return (
    <Dialog title={doc.originalFilename} onClose={onClose}>
      {state.error ? (
        <Alert>{state.error}</Alert>
      ) : !state.url ? (
        <Skeleton />
      ) : doc.contentType === "application/pdf" ? (
        <iframe
          title={t("PDF document preview")}
          src={state.url}
          className="h-[65vh] w-full rounded-lg"
          referrerPolicy="no-referrer"
        />
      ) : (
        <div className="flex justify-center">
          <Image
            unoptimized
            width={1200}
            height={1600}
            src={state.url}
            alt={doc.originalFilename}
            className="max-h-[65vh] max-w-full object-contain"
          />
        </div>
      )}
      <p className="mt-4 text-sm text-slate-500">
        {t(
          "If your browser cannot display this file, close the preview and use Download.",
        )}
      </p>
    </Dialog>
  );
}
