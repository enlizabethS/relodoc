"use client";
import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { useI18n } from "@/lib/i18n/provider";
import { useTemplates } from "@/hooks/useTemplates";
import { useCaseActions } from "@/hooks/useCases";
import { caseCreateSchema } from "@/lib/validators";
import type { CaseIntake } from "@/types/relocation";
import { Input } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
import Link from "next/link";
export function CaseForm() {
  const { t, locale, text } = useI18n();
  const [step, setStep] = useState(1);
  const [templateId, setTemplateId] = useState("");
  const [title, setTitle] = useState("");
  const [intake, setIntake] = useState<CaseIntake>({
    location: "CONSULAR",
    hasHousing: false,
    hasInsurance: false,
    hasFunding: false,
  });
  const [confirmed, setConfirmed] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const templates = useTemplates({ page: 0, size: 100 });
  const { create } = useCaseActions();
  const router = useRouter();
  const toast = useToast();
  if (templates.isPending) return <Skeleton />;
  if (templates.isError)
    return (
      <Alert retry={() => void templates.refetch()}>
        {errorMessage(templates.error, locale)}
      </Alert>
    );
  const selected = templates.data.content.find((v) => v.id === templateId);
  async function submit(e: FormEvent) {
    e.preventDefault();
    if (step < 4) {
      setStep(step + 1);
      return;
    }
    setError(null);
    try {
      const item = await create.mutateAsync(
        caseCreateSchema.parse({ title, templateId, intake }),
      );
      toast(t("Your relocation case is ready."));
      router.push(`/cases/${item.id}`);
    } catch (e) {
      setError(errorMessage(e, locale));
    }
  }
  return (
    <form onSubmit={submit} className="card grid max-w-3xl gap-6">
      <div>
        <p className="eyebrow">
          {t("Case setup")} · {step}/4
        </p>
        <div className="mt-3 flex gap-2" aria-hidden="true">
          {[1, 2, 3, 4].map((n) => (
            <span
              key={n}
              className={`h-1.5 flex-1 rounded ${n <= step ? "bg-brand-700" : "bg-slate-200"}`}
            />
          ))}
        </div>
      </div>
      {step === 1 && (
        <>
          <h2 className="text-xl font-semibold">
            {t("Where and why are you moving?")}
          </h2>
          <Input
            label={t("Case title")}
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
            maxLength={160}
          />
          <Select
            label={t("Country and purpose")}
            value={templateId}
            onChange={(e) => setTemplateId(e.target.value)}
            required
          >
            <option value="">{t("Choose a template")}</option>
            {templates.data.content.map((v) => (
              <option key={v.id} value={v.id}>
                {text(v)}
              </option>
            ))}
          </Select>
          {selected && (
            <p className="rounded-xl bg-brand-50 p-4 text-sm">
              {text(selected, "body")}
            </p>
          )}
          <Link className="text-brand-700 underline" href="/info">
            {t("Explore the knowledge base before choosing")}
          </Link>
        </>
      )}
      {step === 2 && (
        <>
          <h2 className="text-xl font-semibold">
            {t("Where are you applying from?")}
          </h2>
          <fieldset className="grid gap-4">
            <legend className="sr-only">{t("Current location")}</legend>
            {(["CONSULAR", "DESTINATION"] as const).map((value) => (
              <label
                key={value}
                className="flex items-start gap-3 rounded-xl border p-4"
              >
                <input
                  type="radio"
                  name="location"
                  checked={intake.location === value}
                  onChange={() => setIntake({ ...intake, location: value })}
                />
                <span>
                  {t(
                    value === "DESTINATION"
                      ? t("Already in the destination country")
                      : t(
                          "Applying from abroad through the competent representation",
                        ),
                  )}
                </span>
              </label>
            ))}
          </fieldset>
          <p role="note" className="rounded-xl bg-amber-50 p-4 text-sm">
            {t(
              "Your location does not establish a right to file locally. Check lawful stay and eligibility; a consulate may serve lawful residence rather than citizenship.",
            )}
          </p>
        </>
      )}
      {step === 3 && (
        <>
          <h2 className="text-xl font-semibold">
            {t("What have you already arranged?")}
          </h2>
          {(
            [
              ["hasHousing", t("Housing / rental agreement")],
              ["hasInsurance", t("Health insurance")],
              ["hasFunding", t("Income / sponsorship confirmed")],
            ] as const
          ).map(([key, label]) => (
            <label
              key={key}
              className="flex items-center gap-3 rounded-xl border p-4"
            >
              <input
                type="checkbox"
                checked={intake[key]}
                onChange={(e) =>
                  setIntake({ ...intake, [key]: e.target.checked })
                }
              />
              {t(label)}
            </label>
          ))}
          <p className="text-sm text-slate-600">
            {t(
              "Existing arrangements complete preparation actions. Their documents still require upload and expert review.",
            )}
          </p>
        </>
      )}
      {step === 4 && (
        <>
          <h2 className="text-xl font-semibold">
            {t("Review your personal plan")}
          </h2>
          <p className="font-semibold">{selected && text(selected)}</p>
          <p>
            {t(
              intake.location === "DESTINATION"
                ? t("Local eligibility and early address registration")
                : t(
                    "Consular appointment, entry permission and registration after arrival",
                  ),
            )}
          </p>
          <ol className="grid gap-2 rounded-xl bg-slate-50 p-4">
            {[
              t("Preparation and eligibility"),
              t("Evidence and translations"),
              t("Submission to the authority"),
              t("After arrival"),
            ].map((label, i) => (
              <li key={label}>
                {i + 1}. {t(label)}
              </li>
            ))}
          </ol>
          <label className="flex items-start gap-3 text-sm">
            <input
              type="checkbox"
              checked={confirmed}
              onChange={(e) => setConfirmed(e.target.checked)}
              required
            />
            {t(
              "I understand this is a planning checklist; I must confirm the current requirements and my filing eligibility.",
            )}
          </label>
        </>
      )}
      {error && <Alert>{t(error)}</Alert>}
      <div className="flex justify-between gap-3">
        {step > 1 ? (
          <Button
            variant="secondary"
            type="button"
            onClick={() => setStep(step - 1)}
            disabled={create.isPending}
          >
            {t("Previous")}
          </Button>
        ) : (
          <span />
        )}
        <Button
          type="submit"
          disabled={
            create.isPending ||
            !title.trim() ||
            !templateId ||
            (step === 4 && !confirmed)
          }
        >
          {create.isPending
            ? t("Creating…")
            : t(step === 4 ? t("Generate checklist") : t("Next"))}
        </Button>
      </div>
    </form>
  );
}
