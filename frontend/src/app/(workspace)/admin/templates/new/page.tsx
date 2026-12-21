"use client";
import { useI18n } from "@/lib/i18n/provider";
import { TemplateEditor } from "@/components/admin/TemplateEditor";
export default function NewTemplate() {
  const { t } = useI18n();
  return (
    <>
      <h1 className="page-title mb-8">{t("Create country template")}</h1>
      <TemplateEditor />
    </>
  );
}
