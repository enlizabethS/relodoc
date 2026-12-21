"use client";
import { useEffect, useState } from "react";
import { usePathname, useRouter } from "next/navigation";
import { useI18n } from "@/lib/i18n/provider";
import { loadTelegram, type TelegramWebApp } from "@/lib/telegram/sdk";
export function TelegramBridge() {
  const [app, setApp] = useState<TelegramWebApp | null>(null);
  const path = usePathname();
  const router = useRouter();
  const { t } = useI18n();
  useEffect(() => {
    let mounted = true;
    let cleanup = () => {};
    void loadTelegram().then((tg) => {
      if (!tg || !mounted) return;
      setApp(tg);
      const root = document.documentElement;
      root.dataset.telegram = "true";
      const update = () => {
        root.dataset.telegramTheme = tg.colorScheme;
        for (const edge of ["top", "bottom", "left", "right"] as const) {
          const safe = Math.max(
            0,
            Math.min(200, tg.safeAreaInset?.[edge] ?? 0),
          );
          const content = Math.max(
            0,
            Math.min(200, tg.contentSafeAreaInset?.[edge] ?? 0),
          );
          root.style.setProperty("--relodoc-tg-" + edge, safe + content + "px");
        }
        try {
          tg.setHeaderColor("#0f5132");
          tg.setBackgroundColor("#0f5132");
        } catch {}
      };
      update();
      tg.ready();
      tg.expand();
      if (tg.isVersionAtLeast("8.0")) {
        try {
          tg.requestFullscreen?.();
        } catch {}
      }
      const events = [
        "themeChanged",
        "safeAreaChanged",
        "contentSafeAreaChanged",
        "fullscreenChanged",
      ];
      events.forEach((e) => tg.onEvent(e, update));
      cleanup = () => {
        events.forEach((e) => tg.offEvent(e, update));
        delete root.dataset.telegram;
        delete root.dataset.telegramTheme;
      };
    });
    return () => {
      mounted = false;
      cleanup();
    };
  }, []);
  useEffect(() => {
    if (!app) return;
    document.documentElement.dataset.telegramPage = [
      "/login",
      "/register",
    ].includes(path)
      ? "auth"
      : path === "/telegram"
        ? "entry"
        : path === "/"
          ? "landing"
          : "workspace";
    return () => {
      delete document.documentElement.dataset.telegramPage;
    };
  }, [app, path]);
  useEffect(() => {
    if (!app) return;
    const back = () => {
      if (path === "/telegram" || path === "/dashboard") return;
      if (path === "/login" || path === "/register") {
        router.push("/telegram?link=1");
        return;
      }
      router.push(path.startsWith("/cases/") ? "/cases" : "/dashboard");
    };
    if (["/telegram", "/dashboard", "/"].includes(path)) app.BackButton.hide();
    else app.BackButton.show();
    app.BackButton.onClick(back);
    return () => app.BackButton.offClick(back);
  }, [app, path, router]);
  if (!app) return null;
  return (
    <div className="telegram-tools flex flex-wrap items-center justify-between gap-2 px-4 py-2 text-xs">
      <span className="telegram-wordmark">
        <span aria-hidden="true">◈</span> {t("Relodoc in Telegram")}
      </span>
      <div className="flex gap-3">
        <button type="button" onClick={() => router.push("/telegram?link=1")}>
          {t("Telegram settings")}
        </button>
        {app.isVersionAtLeast("8.0") && (
          <button type="button" onClick={() => app.addToHomeScreen?.()}>
            {t("Add to home screen")}
          </button>
        )}
      </div>
    </div>
  );
}
