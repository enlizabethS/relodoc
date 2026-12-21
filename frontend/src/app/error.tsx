"use client";
import { useI18n } from "@/lib/i18n/provider";
import { Button } from "@/components/ui/Button";
export default function ErrorPage({
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  const { t } = useI18n();
  return (
    <main className="mx-auto max-w-xl p-10">
      <h1 className="text-2xl font-semibold">
        {t("We couldn’t load this page")}
      </h1>
      <p className="my-5">
        {t("Please try again. Your saved data is still in your workspace.")}
      </p>
      <Button onClick={reset}>{t("Try again")}</Button>
    </main>
  );
}
