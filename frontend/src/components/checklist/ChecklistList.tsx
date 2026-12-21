"use client";
import type { ChecklistItem } from "@/types/relocation";
import { useI18n } from "@/lib/i18n/provider";
import { ChecklistItemCard } from "./ChecklistItemCard";
export function ChecklistList({
  items,
  archived,
}: {
  items: ChecklistItem[];
  archived: boolean;
}) {
  const { t } = useI18n();
  const phases = [
    t("Preparation and eligibility"),
    t("Evidence and translations"),
    t("Submission to the authority"),
    t("After arrival"),
  ];
  return (
    <div className="grid gap-10">
      {phases.map((label, index) => {
        const group = items
          .filter((i) => i.phase === index + 1)
          .sort((a, b) => a.position - b.position);
        if (!group.length) return null;
        return (
          <section
            key={label}
            aria-labelledby={`phase-${index + 1}`}
            className="grid gap-5"
          >
            <h2 id={`phase-${index + 1}`} className="text-xl font-semibold">
              {t("Phase")} {index + 1} · {t(label)}{" "}
              <span className="text-sm font-normal text-slate-500">
                {group.filter((i) => i.completed).length}/{group.length}
              </span>
            </h2>
            {group.map((item) => (
              <ChecklistItemCard
                key={item.id}
                item={item}
                allItems={items}
                archived={archived}
              />
            ))}
          </section>
        );
      })}
    </div>
  );
}
