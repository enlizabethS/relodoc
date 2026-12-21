"use client";
import { LanguageSwitcher, useI18n } from "@/lib/i18n/provider";
import { useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/hooks/useAuth";
import { Button } from "@/components/ui/Button";
import { useToast, errorMessage } from "@/components/ui/Alert";
export function Header() {
  const { t, locale } = useI18n();
  const { user, logout, demo } = useAuth();
  const router = useRouter();
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  return (
    <header className="flex flex-wrap items-center justify-between gap-3 border-b bg-white px-5 py-4 md:px-10">
      {user?.demo && (
        <div className="w-full rounded-lg bg-amber-50 p-3 text-sm text-amber-900">
          {t("Демо-сессия · тестовые документы · данные изолированы · до")}{" "}
          {new Date(user.demoExpiresAt!).toLocaleTimeString(
            locale === "ru" ? "ru-RU" : "en-GB",
          )}
          <Button
            variant="secondary"
            disabled={busy}
            onClick={async () => {
              setBusy(true);
              try {
                await demo(user.role);
                router.replace(
                  user.role === "ADMIN" ? "/admin/reviews" : "/dashboard",
                );
                router.refresh();
                toast(t("Создан новый демо-кейс."));
              } catch (e) {
                toast(errorMessage(e, locale));
              } finally {
                setBusy(false);
              }
            }}
          >
            {t("Новый демо-кейс")}
          </Button>
        </div>
      )}
      <span className="text-sm text-slate-500">
        {t("Your relocation workspace")}
      </span>
      <div className="flex flex-wrap items-center gap-4">
        <LanguageSwitcher />
        <span className="text-sm font-semibold">
          {t(user?.displayName ?? "")}
          <span className="ml-2 text-xs text-slate-500">
            {t(user?.role ?? "")}
          </span>
        </span>
        <Button
          variant="secondary"
          disabled={busy}
          onClick={async () => {
            setBusy(true);
            try {
              await logout();
              router.replace("/login");
            } catch (e) {
              toast(errorMessage(e, locale));
            } finally {
              setBusy(false);
            }
          }}
        >
          {t("Sign out")}
        </Button>
      </div>
    </header>
  );
}
