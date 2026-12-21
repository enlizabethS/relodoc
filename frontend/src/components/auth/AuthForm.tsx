"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import { useEffect, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/hooks/useAuth";
import { loginSchema, registerSchema, safeNext } from "@/lib/validators";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage } from "@/components/ui/Alert";
export function AuthForm({ register = false }: { register?: boolean }) {
  const { t, locale } = useI18n();
  const auth = useAuth();
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const { refreshSession } = auth;
  useEffect(() => {
    let alive = true;
    void refreshSession().then((user) => {
      if (user && alive)
        router.replace(
          safeNext(
            new URLSearchParams(location.search).get("next") ?? "/dashboard",
          ),
        );
    });
    return () => {
      alive = false;
    };
  }, [refreshSession, router]);
  async function enterDemo(role: "USER" | "ADMIN") {
    setBusy(true);
    setError(null);
    try {
      await auth.demo(role);
      router.replace(role === "ADMIN" ? "/admin/reviews" : "/dashboard");
      router.refresh();
    } catch (e) {
      setError(errorMessage(e, locale));
    } finally {
      setBusy(false);
    }
  }
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setError(null);
    setBusy(true);
    try {
      const body = {
        email: String(form.get("email") ?? ""),
        password: String(form.get("password") ?? ""),
      };
      if (register)
        await auth.register(
          registerSchema.parse({
            ...body,
            displayName: String(form.get("displayName") ?? ""),
          }),
        );
      else await auth.login(loginSchema.parse(body));
      router.replace(
        safeNext(
          new URLSearchParams(location.search).get("next") ?? "/dashboard",
        ),
      );
      router.refresh();
    } catch (e) {
      setError(errorMessage(e, locale));
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      <h2 className="text-2xl font-semibold">
        {register ? t("Create your account") : t("Welcome back")}
      </h2>
      <p className="mt-2 text-slate-500">
        {register
          ? t("Start planning your next chapter.")
          : t("Pick up where you left off.")}
      </p>
      {!register && (
        <div className="my-6 rounded-xl border border-emerald-200 bg-brand-50 p-4">
          <h3 className="font-semibold">
            {t("Войти в демо-режим без регистрации")}
          </h3>
          <p className="mt-2 text-sm text-slate-600">
            {t(
              "Изолированный кейс, тестовые PDF и история ревью. Сессия на 2 часа.",
            )}
          </p>
          <div className="mt-4 flex flex-wrap gap-3">
            <Button disabled={busy} onClick={() => void enterDemo("USER")}>
              {t("Демо: Релокант")}
            </Button>
            <Button
              disabled={busy}
              variant="secondary"
              onClick={() => void enterDemo("ADMIN")}
            >
              {t("Демо: Эксперт")}
            </Button>
          </div>
        </div>
      )}
      <form onSubmit={submit} className="mt-7 grid gap-5">
        {register && (
          <Input
            label={t("Your name")}
            name="displayName"
            autoComplete="name"
            required
            maxLength={100}
          />
        )}
        <Input
          label={t("Email")}
          name="email"
          type="email"
          autoComplete="email"
          required
          maxLength={254}
        />
        <Input
          label={t("Password")}
          name="password"
          type="password"
          autoComplete={register ? "new-password" : "current-password"}
          required
          minLength={register ? 12 : 1}
        />
        {register && (
          <p className="text-xs text-slate-500">
            {t("Use 12–72 characters, within 72 UTF-8 bytes.")}
          </p>
        )}
        {(error || auth.error) && <Alert>{error ?? auth.error}</Alert>}
        <Button type="submit" disabled={busy}>
          {busy
            ? t("Please wait…")
            : register
              ? t("Create account")
              : t("Sign in")}
        </Button>
      </form>
      <p className="mt-6 text-sm">
        <Link
          className="text-brand-700 underline"
          href={register ? "/login" : "/register"}
        >
          {register
            ? t("Already have an account? Sign in")
            : t("New here? Create an account")}
        </Link>
      </p>
    </>
  );
}
