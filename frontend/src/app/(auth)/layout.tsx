"use client";
import { LanguageSwitcher, useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import type { ReactNode } from "react";
export default function AuthLayout({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  return (
    <main className="mx-auto grid min-h-screen max-w-6xl items-center gap-12 p-6 py-16 md:grid-cols-2">
      <section>
        <div className="mb-6">
          <LanguageSwitcher />
        </div>
        <Link href="/" className="text-3xl font-bold">
          ◈ Relodoc
        </Link>
        <h1 className="mt-12 text-5xl font-semibold leading-tight tracking-tight">
          {t("A fresh start.")}
          <br />
          {t("An organised move.")}
        </h1>
        <p className="mt-6 max-w-sm text-lg leading-relaxed text-slate-600">
          {t(
            "A private home for your documents, checklists and expert feedback.",
          )}
        </p>
      </section>
      <section className="card">{children}</section>
    </main>
  );
}
