"use client";
import { useI18n } from "@/lib/i18n/provider";
import { Input } from "@/components/ui/Input";
import { Textarea } from "@/components/ui/Textarea";
import type { RequirementKnowledge } from "@/types/knowledge";
export function KnowledgeFields({
  value,
  onChange,
  position,
}: {
  value: RequirementKnowledge;
  onChange: (value: RequirementKnowledge) => void;
  position: number;
}) {
  const { t } = useI18n();
  return (
    <div className="grid gap-4 rounded-xl bg-slate-50 p-4">
      <h4 className="font-semibold">{t("База знаний и зависимости")}</h4>
      <Input
        label={t("Официальный источник (HTTPS)")}
        type="url"
        pattern="https://.*"
        value={value.sourceUrl ?? ""}
        onChange={(e) =>
          onChange({ ...value, sourceUrl: e.target.value || null })
        }
      />
      <Input
        label={t("Дата проверки источника")}
        type="date"
        value={value.verifiedOn ?? ""}
        onChange={(e) =>
          onChange({ ...value, verifiedOn: e.target.value || null })
        }
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <Input
          label={t("Срок от выдачи: дни")}
          type="number"
          min={1}
          max={3650}
          value={value.validityDays ?? ""}
          onChange={(e) =>
            onChange({
              ...value,
              validityDays: e.target.value ? Number(e.target.value) : null,
              validityMonths: null,
            })
          }
        />
        <Input
          label={t("Или календарные месяцы")}
          type="number"
          min={1}
          max={120}
          value={value.validityMonths ?? ""}
          onChange={(e) =>
            onChange({
              ...value,
              validityMonths: e.target.value ? Number(e.target.value) : null,
              validityDays: null,
            })
          }
        />
      </div>
      <Textarea
        label={t("Правило срока и условия применимости")}
        rows={3}
        maxLength={2000}
        value={value.validityNote}
        onChange={(e) => onChange({ ...value, validityNote: e.target.value })}
      />
      <fieldset>
        <legend className="mb-2 text-sm font-medium">
          {t("Предыдущие шаги, обязательные для завершения")}
        </legend>
        <div className="flex flex-wrap gap-4">
          {position === 1 ? (
            <p className="text-xs text-slate-500">
              {t("Первый шаг не имеет зависимостей.")}
            </p>
          ) : (
            Array.from({ length: position - 1 }, (_, i) => i + 1).map((p) => (
              <label className="flex items-center gap-2 text-sm" key={p}>
                <input
                  type="checkbox"
                  checked={value.dependsOnPositions.includes(p)}
                  onChange={(e) =>
                    onChange({
                      ...value,
                      dependsOnPositions: e.target.checked
                        ? [...value.dependsOnPositions, p].sort((a, b) => a - b)
                        : value.dependsOnPositions.filter((v) => v !== p),
                    })
                  }
                />
                {t("Шаг")} {p}
              </label>
            ))
          )}
        </div>
      </fieldset>
    </div>
  );
}
