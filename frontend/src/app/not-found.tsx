"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
export default function NotFound() {
  const { t } = useI18n();
  return (
    <main className="mx-auto max-w-xl p-10">
      <p className="eyebrow">404</p>
      <h1 className="my-5 text-3xl font-semibold">
        {t("This page isn’t here")}
      </h1>
      <Link href="/dashboard" className="button button-primary">
        {t("Back to workspace")}
      </Link>
    </main>
  );
}
