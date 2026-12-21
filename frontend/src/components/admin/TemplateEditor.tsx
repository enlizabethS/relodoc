"use client";
import { useI18n } from "@/lib/i18n/provider";
import { KnowledgeFields } from "./KnowledgeFields";
import { emptyKnowledge } from "@/types/knowledge";
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { useTemplate, useTemplateActions } from "@/hooks/useTemplates";
import type {
  RequirementTemplate,
  TemplateWrite,
  TemplateItem,
} from "@/types/template";
import { templateWriteSchema } from "@/lib/validators";
import { Input } from "@/components/ui/Input";
import { Textarea } from "@/components/ui/Textarea";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
import { Card } from "@/components/ui/Card";
const blankLocalization = () => ({
  ru: { title: "", body: "", note: "" },
  en: { title: "", body: "", note: "" },
});
const emptyItem = (): TemplateItem => ({
  phase: 2,
  localization: blankLocalization(),
  title: "",
  instructions: "",
  required: true,
  documentRequired: true,
  expiryRequired: false,
});
export function TemplateEditor({ id }: { id?: string }) {
  const { locale } = useI18n();
  const query = useTemplate(id ?? "", true);
  if (id && query.isPending) return <Skeleton />;
  if (id && query.isError)
    return (
      <Alert retry={() => void query.refetch()}>
        {errorMessage(query.error, locale)}
      </Alert>
    );
  return <Editor key={id ?? "new"} initial={id ? query.data : undefined} />;
}
function Editor({ initial }: { initial: RequirementTemplate | undefined }) {
  const { t, locale } = useI18n();
  const [value, setValue] = useState<TemplateWrite>(() =>
    initial
      ? {
          localization: initial.localization,
          countryCode: initial.countryCode,
          title: initial.title,
          description: initial.description,
          published: initial.published,
          archived: Boolean(initial.archivedAt),
          version: initial.version,
          items: initial.items.map(
            ({
              title,
              instructions,
              required,
              documentRequired,
              expiryRequired,
              knowledge,
              phase,
              stepKey,
              localization,
            }) => ({
              title,
              instructions,
              required,
              documentRequired,
              expiryRequired,
              knowledge: knowledge ?? emptyKnowledge,
              phase,
              stepKey,
              localization,
            }),
          ),
        }
      : {
          localization: blankLocalization(),
          countryCode: "",
          title: "",
          description: "",
          published: false,
          archived: false,
          version: null,
          items: [emptyItem()],
        },
  );
  const [error, setError] = useState<string | null>(null);
  const actions = useTemplateActions();
  const router = useRouter();
  const toast = useToast();
  const locked = Boolean(initial?.archivedAt);
  const busy = actions.create.isPending || actions.update.isPending;
  function item(index: number, patch: Partial<TemplateItem>) {
    setValue((v) => ({
      ...v,
      items: v.items.map((row, i) =>
        i === index ? { ...row, ...patch } : row,
      ),
    }));
  }
  function reorder(order: number[]) {
    const indices = new Map(order.map((old, index) => [old + 1, index + 1]));
    const items = order.map((old) => {
      const row = value.items[old]!;
      const knowledge = {
        ...(row.knowledge ?? emptyKnowledge),
        dependsOnPositions: (row.knowledge?.dependsOnPositions ?? [])
          .map((p) => indices.get(p)!)
          .filter((p) => p !== undefined),
      };
      return { ...row, knowledge };
    });
    if (
      items.some((row, index) =>
        row.knowledge.dependsOnPositions.some((p) => p >= index + 1),
      )
    ) {
      setError(
        t(
          "Перемещение нарушит зависимости. Сначала измените зависимости шагов.",
        ),
      );
      return;
    }
    setValue((v) => ({ ...v, items }));
  }
  function move(index: number, delta: number) {
    const other = index + delta;
    if (other < 0 || other >= value.items.length) return;
    const order = value.items.map((_, i) => i);
    [order[index], order[other]] = [order[other]!, order[index]!];
    reorder(order);
  }
  function removeStep(index: number) {
    if (
      value.items.some((row) =>
        row.knowledge?.dependsOnPositions.includes(index + 1),
      )
    ) {
      setError(t("На этот шаг есть зависимости. Сначала уберите их."));
      return;
    }
    reorder(value.items.map((_, i) => i).filter((i) => i !== index));
  }
  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      const body = templateWriteSchema.parse({
        ...value,
        localization: {
          ru: { title: value.title, body: value.description, note: "" },
          en: value.localization?.en ?? {
            title: value.title,
            body: value.description,
            note: "",
          },
        },
        items: value.items.map((row) => ({
          ...row,
          localization: {
            ru: {
              title: row.title,
              body: row.instructions,
              note: row.knowledge?.validityNote ?? "",
            },
            en: row.localization?.en ?? {
              title: row.title,
              body: row.instructions,
              note: row.knowledge?.validityNote ?? "",
            },
          },
        })),
      });
      const saved = initial
        ? await actions.update.mutateAsync({ id: initial.id, body })
        : await actions.create.mutateAsync(body);
      setValue((v) => ({ ...v, version: saved.version }));
      toast(t("Template saved."));
      router.push("/admin/templates");
    } catch (e) {
      setError(errorMessage(e, locale));
    }
  }
  return (
    <form onSubmit={submit} className="grid max-w-4xl gap-6">
      {locked && (
        <p className="rounded-xl bg-amber-50 p-4">
          {t(
            "Archived templates are read-only. Create a new template to publish new requirements.",
          )}
        </p>
      )}
      <fieldset disabled={busy || locked} className="grid min-w-0 gap-6">
        <Card className="grid gap-5">
          <Input
            label={t("Country code (ISO 3166-1 alpha-2)")}
            value={value.countryCode}
            onChange={(e) =>
              setValue((v) => ({
                ...v,
                countryCode: e.target.value.toUpperCase(),
              }))
            }
            disabled={Boolean(initial)}
            required
            minLength={2}
            maxLength={2}
            pattern="[A-Z]{2}"
          />
          <Input
            label={t("Template title")}
            value={value.title}
            onChange={(e) => setValue((v) => ({ ...v, title: e.target.value }))}
            required
            maxLength={160}
          />
          <Textarea
            label={t("Description")}
            value={value.description}
            onChange={(e) =>
              setValue((v) => ({ ...v, description: e.target.value }))
            }
            maxLength={4000}
            rows={3}
          />
          <label className="flex items-center gap-3">
            <input
              type="checkbox"
              checked={value.published}
              onChange={(e) =>
                setValue((v) => ({
                  ...v,
                  published: e.target.checked,
                  archived: e.target.checked ? false : v.archived,
                }))
              }
            />
            {t("Published")}
          </label>
          {initial && (
            <label className="flex items-center gap-3">
              <input
                type="checkbox"
                checked={value.archived}
                onChange={(e) =>
                  setValue((v) => ({
                    ...v,
                    archived: e.target.checked,
                    published: e.target.checked ? false : v.published,
                  }))
                }
              />
              {t(
                "Archive permanently (existing cases keep their requirements)",
              )}
            </label>
          )}
        </Card>
        <Card className="grid gap-4">
          <h2 className="font-semibold">{t("Bilingual template")}</h2>
          <Input
            label={t("English title")}
            value={value.localization?.en.title ?? ""}
            required
            maxLength={160}
            onChange={(e) =>
              setValue((v) => ({
                ...v,
                localization: {
                  ...(v.localization ?? blankLocalization()),
                  en: {
                    ...(v.localization ?? blankLocalization()).en,
                    title: e.target.value,
                  },
                },
              }))
            }
          />
          <Textarea
            label={t("English description")}
            value={value.localization?.en.body ?? ""}
            maxLength={4000}
            onChange={(e) =>
              setValue((v) => ({
                ...v,
                localization: {
                  ...(v.localization ?? blankLocalization()),
                  en: {
                    ...(v.localization ?? blankLocalization()).en,
                    body: e.target.value,
                  },
                },
              }))
            }
          />
        </Card>
        <h2 className="text-xl font-semibold">{t("Checklist requirements")}</h2>
        {value.items.map((row, index) => (
          <Card key={index} className="grid gap-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h3 className="font-semibold">
                {t("Step")} {index + 1}
              </h3>
              <div className="flex gap-2">
                <Button
                  variant="secondary"
                  disabled={index === 0}
                  onClick={() => move(index, -1)}
                  aria-label={`${t("Move step")} ${index + 1} ${t("up")}`}
                >
                  ↑
                </Button>
                <Button
                  variant="secondary"
                  disabled={index === value.items.length - 1}
                  onClick={() => move(index, 1)}
                  aria-label={`${t("Move step")} ${index + 1} ${t("down")}`}
                >
                  ↓
                </Button>
                <Button
                  variant="secondary"
                  disabled={value.items.length === 1}
                  onClick={() => removeStep(index)}
                >
                  {t("Remove")}
                </Button>
              </div>
            </div>
            <Input
              label={t("Requirement title")}
              value={row.title}
              onChange={(e) => item(index, { title: e.target.value })}
              required
              maxLength={160}
            />
            <Textarea
              label={t("Instructions")}
              value={row.instructions}
              onChange={(e) => item(index, { instructions: e.target.value })}
              maxLength={4000}
            />
            <Input
              label={t("English title")}
              value={row.localization?.en.title ?? ""}
              required
              maxLength={160}
              onChange={(e) =>
                item(index, {
                  localization: {
                    ...(row.localization ?? blankLocalization()),
                    en: {
                      ...(row.localization ?? blankLocalization()).en,
                      title: e.target.value,
                    },
                  },
                })
              }
            />
            <Textarea
              label={t("English instructions")}
              value={row.localization?.en.body ?? ""}
              maxLength={4000}
              onChange={(e) =>
                item(index, {
                  localization: {
                    ...(row.localization ?? blankLocalization()),
                    en: {
                      ...(row.localization ?? blankLocalization()).en,
                      body: e.target.value,
                    },
                  },
                })
              }
            />
            <Textarea
              label={t("English validity note")}
              value={row.localization?.en.note ?? ""}
              maxLength={2000}
              onChange={(e) =>
                item(index, {
                  localization: {
                    ...(row.localization ?? blankLocalization()),
                    en: {
                      ...(row.localization ?? blankLocalization()).en,
                      note: e.target.value,
                    },
                  },
                })
              }
            />
            <Input
              type="number"
              label={t("Phase")}
              min={1}
              max={4}
              value={row.phase ?? 2}
              onChange={(e) => item(index, { phase: Number(e.target.value) })}
            />
            <KnowledgeFields
              value={row.knowledge ?? emptyKnowledge}
              position={index + 1}
              onChange={(knowledge) => item(index, { knowledge })}
            />
            <div className="flex flex-wrap gap-5">
              <label className="flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={row.required}
                  onChange={(e) => item(index, { required: e.target.checked })}
                />
                {t("Required step")}
              </label>
              <label className="flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={row.documentRequired}
                  onChange={(e) =>
                    item(index, {
                      documentRequired: e.target.checked,
                      expiryRequired: e.target.checked
                        ? row.expiryRequired
                        : false,
                    })
                  }
                />
                {t("Document required")}
              </label>
              <label className="flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={row.expiryRequired}
                  disabled={!row.documentRequired}
                  onChange={(e) =>
                    item(index, { expiryRequired: e.target.checked })
                  }
                />
                {t("Expiry required")}
              </label>
            </div>
          </Card>
        ))}
        <Button
          variant="secondary"
          disabled={value.items.length >= 100}
          onClick={() =>
            setValue((v) => ({ ...v, items: [...v.items, emptyItem()] }))
          }
        >
          {t("+ Add requirement")}
        </Button>
      </fieldset>
      {error && <Alert>{t(error)}</Alert>}
      <Button type="submit" disabled={busy || locked}>
        {busy ? t("Saving…") : t("Save template")}
      </Button>
    </form>
  );
}
