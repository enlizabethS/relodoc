"use client";
import { useState } from "react";
import { useI18n } from "@/lib/i18n/provider";
import {
  calculateFinance,
  parseMoney,
  financeYear,
  financeVerifiedOn,
  financeSources,
  type FinanceRoute,
} from "@/lib/finance/calculator";
import { Input } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Card } from "@/components/ui/Card";
export function FinanceCalculator({
  initialRoute = "AT",
  targetSubmissionDate,
}: {
  initialRoute?: FinanceRoute;
  targetSubmissionDate?: string | null;
}) {
  const { locale, t } = useI18n();
  const [route, setRoute] = useState<FinanceRoute>(initialRoute);
  const [age, setAge] = useState("23");
  const [adults, setAdults] = useState("1");
  const [children, setChildren] = useState("0");
  const [rent, setRent] = useState("400");
  const [insurance, setInsurance] = useState("0");
  const [reduced, setReduced] = useState(false);
  let result: ReturnType<typeof calculateFinance> | null = null;
  try {
    result = calculateFinance({
      route,
      age: age ? Number(age) : NaN,
      adults: adults ? Number(adults) : NaN,
      children: children ? Number(children) : NaN,
      rentCents: parseMoney(rent),
      insuranceCents: parseMoney(insurance),
      reducedBlueCard: reduced,
    });
  } catch {
    result = null;
  }
  const format = (cents: number, currency: string) =>
    new Intl.NumberFormat(locale === "ru" ? "ru-RU" : "en-GB", {
      style: "currency",
      currency,
    }).format(cents / 100);
  const source = financeSources[route];
  return (
    <Card className="my-8">
      <h2 id="finance-calculator" className="text-xl font-semibold">
        {t("Financial evidence calculator")}
      </h2>
      <p className="mt-2 text-sm text-slate-500">
        {t("Rules year")}: {financeYear} · {t("Verified on")}:{" "}
        {financeVerifiedOn}
      </p>
      <p className="my-4 rounded-xl bg-amber-50 p-3 text-sm">
        {targetSubmissionDate &&
        Number(targetSubmissionDate.slice(0, 4)) !== financeYear
          ? t(
              "Your filing year differs from these rules. Recheck the new year's thresholds before relying on this estimate.",
            )
          : t(
              "These are dated planning figures. Recheck the rules for the year of application; fees and moving costs are separate.",
            )}
      </p>
      <div className="grid gap-4 sm:grid-cols-2">
        <Select
          label={t("Calculation route")}
          value={route}
          onChange={(e) => {
            setRoute(e.target.value as FinanceRoute);
            setAdults("1");
            setChildren("0");
            setAge("23");
            setRent("400");
            setInsurance("0");
          }}
        >
          {(Object.keys(financeSources) as FinanceRoute[]).map((v) => (
            <option key={v} value={v}>
              {financeSources[v].label[locale]}
            </option>
          ))}
        </Select>
        {route === "AT" && (
          <>
            <Input
              label={t("Applicant age")}
              type="number"
              min={0}
              max={120}
              value={age}
              onChange={(e) => setAge(e.target.value)}
            />
            <Input
              label={t("Monthly housing cost (EUR)")}
              inputMode="decimal"
              value={rent}
              onChange={(e) => setRent(e.target.value)}
            />
            <Input
              label={t("Monthly insurance cost (EUR)")}
              inputMode="decimal"
              value={insurance}
              onChange={(e) => setInsurance(e.target.value)}
            />
          </>
        )}
        {["AT", "ES", "PT"].includes(route) && (
          <>
            <Input
              label={t("Adults including applicant")}
              type="number"
              min={1}
              max={route === "AT" ? 2 : 10}
              value={adults}
              onChange={(e) => setAdults(e.target.value)}
            />
            <Input
              label={t("Dependent children")}
              type="number"
              min={0}
              max={10}
              value={children}
              onChange={(e) => setChildren(e.target.value)}
            />
          </>
        )}
        {route === "DE" && (
          <label className="flex items-center gap-3 text-sm">
            <input
              type="checkbox"
              checked={reduced}
              onChange={(e) => setReduced(e.target.checked)}
            />
            {t("Eligible for the reduced Blue Card threshold")}
          </label>
        )}
      </div>
      {result ? (
        <div className="my-5 rounded-xl bg-brand-50 p-5" aria-live="polite">
          <p className="text-sm font-semibold">
            {t(
              result.basis === "SAVINGS"
                ? "Funds to demonstrate"
                : result.basis === "GROSS_SALARY"
                  ? "Required gross salary"
                  : "Regular resources / income",
            )}
          </p>
          <dl className="mt-4 grid gap-4 sm:grid-cols-2">
            <div>
              <dt className="text-sm">{t("Monthly")}</dt>
              <dd
                className="text-2xl font-semibold"
                data-testid="finance-monthly"
              >
                {format(result.monthlyCents, result.currency)}
              </dd>
            </div>
            <div>
              <dt className="text-sm">{t("Annual / twelve months")}</dt>
              <dd
                className="text-2xl font-semibold"
                data-testid="finance-annual"
              >
                {format(result.annualCents, result.currency)}
              </dd>
            </div>
          </dl>
          <p className="mt-3 text-xs">
            {t(
              "Calculated in cents; monthly minimums round up. The annual figure uses the unrounded rule basis.",
            )}
          </p>
        </div>
      ) : (
        <p role="alert" className="my-4 text-red-800">
          {t("Enter valid parameters within the shown limits.")}
        </p>
      )}
      <p className="text-sm leading-relaxed">{source.proof[locale]}</p>
      <ul className="mt-4 flex flex-wrap gap-3 text-sm">
        {source.urls.map((url, i) => (
          <li key={url}>
            <a
              href={url}
              target="_blank"
              rel="noreferrer"
              className="text-brand-700 underline"
            >
              {t("Official source")} {i + 1} ↗
            </a>
          </li>
        ))}
      </ul>
    </Card>
  );
}
