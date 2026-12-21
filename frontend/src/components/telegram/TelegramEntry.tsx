"use client";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { useAuth } from "@/hooks/useAuth";
import { useI18n, LanguageSwitcher } from "@/lib/i18n/provider";
import { loadTelegram, type TelegramWebApp } from "@/lib/telegram/sdk";
import { Button } from "@/components/ui/Button";
import { sessionRequest } from "@/lib/api/http-client";
export function TelegramEntry() {
  const auth = useAuth(),
    { t } = useI18n(),
    router = useRouter(),
    params = useSearchParams();
  const [app, setApp] = useState<TelegramWebApp | null>(null),
    [loaded, setLoaded] = useState(false),
    [error, setError] = useState(false),
    [busy, setBusy] = useState(false),
    [linked, setLinked] = useState(false);
  const started = useRef(false);
  const linkMode = params.get("link") === "1";
  useEffect(() => {
    let live = true;
    void loadTelegram().then((x) => {
      if (live) {
        setApp(x);
        setLoaded(true);
      }
    });
    return () => {
      live = false;
    };
  }, []);
  function destination(raw: string) {
    const p = new URLSearchParams(raw).get("start_param");
    return p === "cases"
      ? "/cases"
      : p === "info"
        ? "/info"
        : p === "calculator"
          ? "/info#finance-calculator"
          : "/dashboard";
  }
  useEffect(() => {
    if (!app || linkMode || auth.status !== "anonymous" || started.current)
      return;
    started.current = true;
    void fetch("/api/auth/telegram", {
      method: "POST",
      credentials: "same-origin",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ initData: app.initData }),
    })
      .then(async (res) => {
        if (!res.ok) throw new Error();
        await auth.refreshSession();
        router.replace(destination(app.initData));
        router.refresh();
      })
      .catch(() => setError(true));
  }, [app, linkMode, auth, router]);
  async function connect(remove = false) {
    if (!app) return;
    setBusy(true);
    setError(false);
    try {
      const run = () =>
        fetch("/api/auth/telegram/link", {
          method: remove ? "DELETE" : "POST",
          credentials: "same-origin",
          headers: { "Content-Type": "application/json" },
          body: remove ? null : JSON.stringify({ initData: app.initData }),
        });
      let res = await run();
      if (res.status === 401) {
        await sessionRequest();
        res = await run();
      }
      if (!res.ok) throw new Error();
      setLinked(!remove);
    } catch {
      setError(true);
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className="mx-auto flex min-h-[80vh] max-w-lg flex-col justify-center gap-5 p-6">
      <div className="flex justify-between">
        <Link href="/" className="text-xl font-bold">
          {t("Relodoc")}
        </Link>
        <LanguageSwitcher />
      </div>
      <h1 className="text-3xl font-semibold">
        {t("Your relocation, inside Telegram")}
      </h1>
      <p>
        {t(
          "Your usual cases, files and pre-checks, with a secure Telegram session.",
        )}
      </p>
      {!loaded || auth.status === "loading" ? (
        <p role="status">{t("Connecting to Telegram…")}</p>
      ) : !app ? (
        <>
          <p>
            {t(
              "Open this page using the Open Relodoc button in the Telegram bot. Your browser account continues to work normally.",
            )}
          </p>
          <Link href="/login">{t("Sign in with email")}</Link>
        </>
      ) : auth.user ? (
        <>
          <p>
            {t("Signed in as")} {auth.user.displayName}
          </p>
          <Button onClick={() => router.replace(destination(app.initData))}>
            {t("Continue to Relodoc")}
          </Button>
          {!auth.user.email.endsWith("@telegram.relodoc.invalid") &&
            !auth.user.demo && (
              <>
                <Button
                  variant="secondary"
                  disabled={busy || linked}
                  onClick={() => void connect()}
                >
                  {t("Link this web account to Telegram")}
                </Button>
                <Button
                  variant="secondary"
                  disabled={busy}
                  onClick={() => void connect(true)}
                >
                  {t("Disconnect Telegram")}
                </Button>
              </>
            )}
          {linked && (
            <p role="status">
              {t(
                "Telegram linked. Use /notify_on in the bot to enable personal alerts.",
              )}
            </p>
          )}
        </>
      ) : linkMode ? (
        <>
          <p>
            {t(
              "Sign in to your existing email account first, then confirm linking here. Accounts are never merged by name or username.",
            )}
          </p>
          <Link href="/login?next=%2Ftelegram%3Flink%3D1">
            {t("Sign in with email")}
          </Link>
        </>
      ) : (
        <p role="status">{t("Connecting to Telegram…")}</p>
      )}
      {error && (
        <div role="alert" className="rounded-xl border border-red-200 p-4">
          <p>
            {t(
              "Telegram connection failed or this Telegram identity is already linked. Reopen the Mini App for fresh sign-in data. Your existing account has not been changed.",
            )}
          </p>
          <Link href="/login">{t("Sign in with email")}</Link>
        </div>
      )}
      <p className="text-xs opacity-70">
        {t(
          "Chat attachments are processed by Telegram. For sensitive documents, use the usual secure web upload. Pre-checks are informational and do not replace official decisions.",
        )}
      </p>
    </main>
  );
}
