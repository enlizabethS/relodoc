"use client";
import { FinanceCalculator } from "@/components/finance/FinanceCalculator";
import { useMemo, useState } from "react";
import Link from "next/link";
import { LanguageSwitcher, useI18n } from "@/lib/i18n/provider";
import {
  directions,
  documentRules,
  glossary,
  verifiedOn,
} from "@/lib/knowledge/content";
import { useAuth } from "@/hooks/useAuth";
import { AppShell } from "@/components/layout/AppShell";
import { Input } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
export default function InfoPage() {
  const { t, locale } = useI18n();
  const { user } = useAuth();
  const [search, setSearch] = useState("");
  const [country, setCountry] = useState("");
  const entries = useMemo(
    () =>
      glossary.filter(
        (v) =>
          (!country || v.country.includes(country)) &&
          `${v.term} ${v.ru} ${v.en}`
            .toLocaleLowerCase(locale)
            .includes(search.trim().toLocaleLowerCase(locale)),
      ),
    [country, search, locale],
  );
  const content = (
    <div className="grid gap-10">
      <header>
        <p className="eyebrow">Relodoc · {t("Knowledge base")}</p>
        <h1 className="mt-3 text-3xl font-semibold">
          {t("Understand your relocation before starting")}
        </h1>
        <p className="mt-4 max-w-3xl text-sm text-slate-600">
          {locale === "ru"
            ? "Сверено 17.12.2026. Сроки и суммы имеют условия и меняются; откройте официальный источник перед подачей. Этот справочник помогает планировать и не заменяет решение ведомства."
            : "Verified on 17 December 2026. Timelines and amounts are conditional and may change; open the official source before filing. This guide supports planning and does not replace an authority's decision."}
        </p>
        <p className="sr-only">{verifiedOn}</p>
        <nav className="mt-5 flex flex-wrap gap-4 text-brand-700 underline">
          <a href="#directions">{t("Five directions")}</a>
          <a href="#documents">{t("Document rules")}</a>
          <a href="#glossary">{t("Relocation glossary")}</a>
        </nav>
      </header>
      <section id="directions">
        <h2 className="mb-5 text-2xl font-semibold">{t("Five directions")}</h2>
        <div className="grid gap-5 lg:grid-cols-2">
          {directions.map((d) => (
            <article key={d.code} className="card">
              <p className="eyebrow">{d.code}</p>
              <h3 className="mt-2 text-xl font-semibold">{d.title[locale]}</h3>
              <dl className="mt-5 grid gap-4 text-sm">
                <div>
                  <dt className="font-semibold">{t("Processing time")}</dt>
                  <dd className="mt-1 leading-relaxed">{d.timing[locale]}</dd>
                </div>
                <div>
                  <dt className="font-semibold">{t("Finances and budget")}</dt>
                  <dd className="mt-1 leading-relaxed">{d.funds[locale]}</dd>
                </div>
                <div>
                  <dt className="font-semibold">
                    {t("Competent authorities")}
                  </dt>
                  <dd className="mt-1">{t(d.authority)}</dd>
                </div>
              </dl>
              <p className="my-5 rounded-xl bg-amber-50 p-3 text-sm">
                {d.distinction[locale]}
              </p>
              <ul className="flex flex-wrap gap-3 text-sm">
                {d.links.map((link) => (
                  <li key={link.url}>
                    <a
                      href={link.url}
                      target="_blank"
                      rel="noreferrer"
                      className="font-semibold text-brand-700 underline"
                    >
                      {t(link.name)} ↗
                    </a>
                  </li>
                ))}
              </ul>
              <Link
                className="button button-secondary mt-5 inline-flex"
                href="/cases/new"
              >
                {t("Start a personal plan")}
              </Link>
            </article>
          ))}
        </div>
      </section>
      <section id="documents">
        <h2 className="mb-5 text-2xl font-semibold">{t("Document rules")}</h2>
        <div className="grid gap-5 md:grid-cols-2">
          {documentRules.map((rule) => (
            <article className="card" key={rule.url + rule.title.en}>
              <h3 className="text-lg font-semibold">{rule.title[locale]}</h3>
              <p className="my-4 text-sm leading-relaxed">
                {rule.body[locale]}
              </p>
              <a
                className="text-sm font-semibold text-brand-700 underline"
                href={rule.url}
                target="_blank"
                rel="noreferrer"
              >
                {t("Official source ↗")}
              </a>
            </article>
          ))}
        </div>
      </section>
      <section id="finance">
        <FinanceCalculator />
      </section>
      <section id="glossary">
        <h2 className="mb-5 text-2xl font-semibold">
          {t("Relocation glossary")}
        </h2>
        <div className="mb-5 grid gap-4 sm:grid-cols-2">
          <Input
            label={t("Search terms")}
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <Select
            label={t("Country filter")}
            value={country}
            onChange={(e) => setCountry(e.target.value)}
          >
            <option value="">{t("All countries")}</option>
            {directions.map((d) => (
              <option key={d.code} value={d.code}>
                {d.title[locale]}
              </option>
            ))}
          </Select>
        </div>
        <p className="mb-4 text-sm text-slate-500" role="status">
          {t("Results")}: {entries.length}
        </p>
        <dl className="grid gap-3">
          {entries.map((entry) => (
            <div key={entry.term} className="rounded-xl border bg-white p-4">
              <dt className="font-semibold">
                {entry.term}{" "}
                <span className="ml-2 text-xs text-slate-500">
                  {entry.country}
                </span>
              </dt>
              <dd className="mt-2 text-sm leading-relaxed">{entry[locale]}</dd>
            </div>
          ))}
        </dl>
        {!entries.length && <p>{t("No matching terms")}</p>}
      </section>
    </div>
  );
  return user ? (
    <AppShell>{content}</AppShell>
  ) : (
    <>
      <header className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 p-6">
        <Link className="text-2xl font-bold" href="/">
          ◈ Relodoc
        </Link>
        <nav className="flex items-center gap-4">
          <LanguageSwitcher />
          <Link href="/login">{t("Sign in")}</Link>
        </nav>
      </header>
      <main className="mx-auto max-w-7xl p-6 pb-16">{content}</main>
    </>
  );
}
