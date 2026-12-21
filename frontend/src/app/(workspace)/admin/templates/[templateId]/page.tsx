"use client";
import { use } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { TemplateEditor } from "@/components/admin/TemplateEditor";
export default function EditTemplate({
  params,
}: {
  params: Promise<{ templateId: string }>;
}) {
  const { t } = useI18n();
  const { templateId } = use(params);
  return (
    <>
      <h1 className="page-title mb-8">{t("Edit requirement template")}</h1>
      <TemplateEditor id={templateId} />
    </>
  );
}
