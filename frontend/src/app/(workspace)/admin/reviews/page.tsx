"use client";
import { useI18n } from "@/lib/i18n/provider";
import { ReviewQueue } from "@/components/admin/ReviewQueue";
export default function Reviews() {
  const { t } = useI18n();
  return (
    <>
      <p className="eyebrow mb-2">{t("Expert workspace")}</p>
      <h1 className="page-title mb-3">{t("Document review")}</h1>
      <p className="mb-8 text-slate-500">
        {t("Check each file against the original checklist requirement.")}
      </p>
      <ReviewQueue />
    </>
  );
}
