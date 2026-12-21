"use client";
import { useI18n } from "@/lib/i18n/provider";
import { Progress } from "@/components/ui/Progress";
export function DualProgress({
  self,
  expert,
}: {
  self: number;
  expert: number;
}) {
  const { t } = useI18n();
  return (
    <div className="grid gap-4">
      <Progress value={self} label={t("Self-prepared package")} />
      <Progress value={expert} label={t("Expert-approved documents")} />
      <p className="text-xs text-slate-500">
        {t(
          "Preparation covers required steps. Expert approval covers required documents and is optional. Neither is an authority decision.",
        )}
      </p>
    </div>
  );
}
