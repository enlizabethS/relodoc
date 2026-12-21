"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import type { RelocationCase } from "@/types/relocation";
import { Card } from "@/components/ui/Card";
import { DualProgress } from "@/components/preparation/DualProgress";
import { Badge } from "@/components/ui/Badge";
export function CaseCard({ item }: { item: RelocationCase }) {
  const { t } = useI18n();
  return (
    <Card>
      <div className="mb-6 flex items-start justify-between gap-3">
        <div>
          <p className="eyebrow">{item.countryCode}</p>
          <Link
            className="mt-2 block text-xl font-semibold hover:underline"
            href={`/cases/${item.id}`}
          >
            {t(item.title)}
          </Link>
        </div>
        <Badge>{item.status === "ACTIVE" ? t("Active") : t("Archived")}</Badge>
      </div>
      <DualProgress
        self={item.selfPreparedPercent ?? item.readiness}
        expert={item.expertReviewedPercent ?? 0}
      />
      <p className="mt-4 text-sm text-slate-500">
        {item.items.length} {t("steps · Template v")}
        {item.templateVersion}
      </p>
    </Card>
  );
}
