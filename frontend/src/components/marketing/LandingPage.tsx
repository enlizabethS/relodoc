"use client";
import Link from "next/link";
import { useState } from "react";
import { useRouter } from "next/navigation";
import { LanguageSwitcher, useI18n } from "@/lib/i18n/provider";
import { useAuth } from "@/hooks/useAuth";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage } from "@/components/ui/Alert";
export function LandingPage({
  contacts,
}: {
  contacts: {
    email: string;
    github: string;
    linkedin: string;
    telegram: string;
  };
}) {
  const { t, locale } = useI18n();
  const { demo } = useAuth();
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const routes = [
    {
      code: "AT",
      name: "Austria · JKU student",
      body: "Admission, funds, housing and a clear path to Magistrat Linz.",
    },
    {
      code: "DE",
      name: "Germany · EU Blue Card",
      body: "Qualifications, employment, insurance and arrival registration.",
    },
    {
      code: "ES",
      name: "Spain · Digital Nomad",
      body: "Remote work evidence, translations and UGE filing preparation.",
    },
    {
      code: "PT",
      name: "Portugal · D7",
      body: "Regular resources, NIF, housing and consular preparation.",
    },
    {
      code: "AE",
      name: "UAE · Dubai",
      body: "Compare the remote-work and freelance tracks before collecting documents.",
    },
  ];
  return (
    <main className="min-h-screen overflow-x-clip">
      <header className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-5 px-5 py-6">
        <Link href="/" className="text-2xl font-bold text-brand-700">
          ◈ Relodoc
        </Link>
        <nav
          aria-label={t("Main navigation")}
          className="flex flex-wrap items-center gap-x-5 gap-y-3 text-sm"
        >
          <a href="#about">{t("About")}</a>
          <a href="#routes">{t("Routes")}</a>
          <a href="#contacts">{t("Contacts")}</a>
          <Link href="/login">{t("Sign in")}</Link>
          <LanguageSwitcher />
        </nav>
      </header>
      <section className="mx-auto grid max-w-6xl items-center gap-10 px-5 pb-16 pt-12 lg:grid-cols-[1.2fr_1fr]">
        <div>
          <p className="eyebrow">
            {t("A practical companion for your next chapter")}
          </p>
          <h1 className="mt-5 text-4xl font-semibold leading-tight tracking-tight sm:text-6xl">
            {t("A relocation plan you can finish yourself.")}
          </h1>
          <p className="mt-6 max-w-xl text-lg leading-relaxed text-slate-600">
            {t(
              "Know what to collect, when to renew it and what still needs attention. Prepare your package independently and ask an expert only when you want a second opinion.",
            )}
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <Link className="button button-primary" href="/register">
              {t("Create your workspace →")}
            </Link>
            <Button
              variant="secondary"
              disabled={busy}
              onClick={async () => {
                setBusy(true);
                setError(null);
                try {
                  await demo("USER");
                  router.push("/dashboard");
                } catch (e) {
                  setError(errorMessage(e, locale));
                } finally {
                  setBusy(false);
                }
              }}
            >
              {t(busy ? "Opening demo…" : "Try Live Demo")}
            </Button>
          </div>
          {error && (
            <div className="mt-4">
              <Alert>{error}</Alert>
            </div>
          )}
          <p className="mt-4 text-sm text-slate-500">
            {t(
              "No registration for the demo. All demo documents are fictional.",
            )}
          </p>
        </div>
        <div className="rounded-[2rem] bg-brand-700 p-7 text-white sm:p-10">
          <p className="text-xs uppercase tracking-widest text-emerald-200">
            {t("One workspace. A clearer picture.")}
          </p>
          <h2 className="my-7 text-3xl font-semibold">
            {t("From an appointment date to a prepared package.")}
          </h2>
          <ul className="grid gap-5 text-sm">
            {[
              "Personalised steps, not an unexplained list of files.",
              "Dates, apostilles, translations and family documents in context.",
              "Local pre-check first. Optional expert feedback when requested.",
              "A PDF inventory and a ZIP ready to take with you.",
            ].map((key) => (
              <li className="border-t border-white/20 pt-4" key={key}>
                {t(key)}
              </li>
            ))}
          </ul>
          <p className="mt-8 text-xs leading-relaxed text-emerald-100">
            {t(
              "Progress tracks preparation, not a visa approval or an authority decision.",
            )}
          </p>
        </div>
      </section>
      <section id="about" className="scroll-mt-5 bg-white px-5 py-16">
        <div className="mx-auto max-w-6xl">
          <p className="eyebrow">{t("About Relodoc")}</p>
          <h2 className="mt-4 text-3xl font-semibold">
            {t("Four steps from uncertainty to an organised package")}
          </h2>
          <div className="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {[
              {
                title: "Smart route intake",
                body: "A short wizard adapts phases and dependencies to your situation.",
              },
              {
                title: "Dates and legalisation",
                body: "Track freshness windows, apostilles, translations and arrival dates.",
              },
              {
                title: "Document pre-check",
                body: "Inspect PDF text and scan quality locally. Understand warnings before submitting.",
              },
              {
                title: "Your prepared package",
                body: "Complete your checklist, export the inventory and download current files.",
              },
            ].map((step, index) => (
              <article
                className="rounded-2xl border border-slate-200 p-5"
                key={step.title}
              >
                <span className="text-3xl font-semibold text-brand-500">
                  {String(index + 1).padStart(2, "0")}
                </span>
                <h3 className="mt-4 text-lg font-semibold">{t(step.title)}</h3>
                <p className="mt-3 text-sm leading-relaxed text-slate-600">
                  {t(step.body)}
                </p>
              </article>
            ))}
          </div>
        </div>
      </section>
      <section id="routes" className="mx-auto max-w-6xl scroll-mt-5 px-5 py-16">
        <p className="eyebrow">{t("Five starting points")}</p>
        <h2 className="mt-4 text-3xl font-semibold">
          {t("Find the route that fits your next move")}
        </h2>
        <p className="mt-4 max-w-3xl text-slate-600">
          {t(
            "Explore official sources and practical guidance before creating a personal plan. Requirements depend on your circumstances.",
          )}
        </p>
        <div className="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {routes.map((route) => (
            <article
              className="flex flex-col rounded-2xl border border-slate-200 bg-white p-6"
              key={route.code}
            >
              <span className="w-fit rounded-lg bg-brand-50 px-3 py-2 text-sm font-bold text-brand-700">
                {route.code}
              </span>
              <h3 className="mt-5 text-xl font-semibold">{t(route.name)}</h3>
              <p className="my-4 flex-1 text-sm leading-relaxed text-slate-600">
                {t(route.body)}
              </p>
              <Link
                className="font-semibold text-brand-700 underline"
                href="/info"
              >
                {t("Explore the knowledge base →")}
              </Link>
            </article>
          ))}
        </div>
      </section>
      <section className="bg-brand-700 px-5 py-12 text-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-6">
          <div>
            <h2 className="text-2xl font-semibold">
              {t("Keep your plan close on your phone")}
            </h2>
            <p className="mt-3 max-w-2xl text-sm text-emerald-100">
              {t(
                "Open Relodoc over HTTPS. On iPhone use Safari: Share → Add to Home Screen. On Android use the browser's Install app menu. Your documents still require a connection.",
              )}
            </p>
          </div>
          <Link
            href="/login"
            className="rounded-xl bg-white px-5 py-3 font-semibold text-brand-700"
          >
            {t("Open your workspace")}
          </Link>
        </div>
      </section>
      <footer
        id="contacts"
        className="scroll-mt-5 border-t border-slate-200 bg-white px-5 py-12"
      >
        <div className="mx-auto grid max-w-6xl gap-8 md:grid-cols-2">
          <div>
            <h2 className="text-2xl font-bold">Relodoc</h2>
            <p className="mt-4 max-w-lg text-sm leading-relaxed text-slate-600">
              {t(
                "Our mission is to make relocation preparation understandable, private and manageable without mandatory intermediaries.",
              )}
            </p>
            <p className="mt-4 max-w-lg text-xs leading-relaxed text-slate-500">
              {t(
                "Relodoc is an informational planning assistant. Automated checks and expert comments do not replace official requirements, certified advice or the authority's decision.",
              )}
            </p>
          </div>
          <div>
            <h2 className="text-lg font-semibold">
              {t("Contacts and author")}
            </h2>
            <a
              className="mt-4 block break-all text-brand-700 underline"
              href={`mailto:${contacts.email}`}
            >
              {contacts.email}
            </a>
            <div className="mt-5 flex flex-wrap gap-5">
              {contacts.github && (
                <a href={contacts.github} target="_blank" rel="noreferrer">
                  {t("GitHub")}
                </a>
              )}
              {contacts.linkedin && (
                <a href={contacts.linkedin} target="_blank" rel="noreferrer">
                  {t("LinkedIn")}
                </a>
              )}
              {contacts.telegram && (
                <a href={contacts.telegram} target="_blank" rel="noreferrer">
                  {t("Telegram")}
                </a>
              )}
            </div>
            <Link
              href="/info"
              className="mt-6 inline-block text-sm text-brand-700 underline"
            >
              {t("Read the relocation guide")}
            </Link>
          </div>
        </div>
      </footer>
    </main>
  );
}
