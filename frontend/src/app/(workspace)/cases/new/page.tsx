"use client";
import { useI18n } from "@/lib/i18n/provider";
import { CaseForm } from "@/components/cases/CaseForm";
export default function NewCase() {
  const { t } = useI18n();
  return (
    <>
      <h1 className="page-title mb-3">{t("Start a relocation case")}</h1>
      <p className="mb-8 text-slate-500">
        {t("Choose a template to build your personal checklist.")}
      </p>
      <CaseForm />
    </>
  );
}
