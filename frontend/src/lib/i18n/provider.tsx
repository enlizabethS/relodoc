"use client";
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import dictionary from "./messages.json";
export type Locale = "ru" | "en";
export interface LocalizedContent {
  ru: { title: string; body: string; note: string };
  en: { title: string; body: string; note: string };
}
export function translate(source: string, locale: Locale): string {
  const entry = (dictionary as Record<string, { ru: string; en: string }>)[
    source
  ];
  return entry ? entry[locale] : source;
}
interface LanguageContext {
  locale: Locale;
  setLocale: (locale: Locale) => void;
  t: (source: string) => string;
  text: (
    value: {
      title: string;
      instructions?: string;
      description?: string;
      localization?: LocalizedContent | null;
    },
    field?: "title" | "body" | "note",
  ) => string;
}
const Context = createContext<LanguageContext | null>(null);
export function I18nProvider({
  children,
  initialLocale,
}: {
  children: ReactNode;
  initialLocale: Locale;
}) {
  const [locale, setLanguage] = useState(initialLocale);
  const setLocale = useCallback((value: Locale) => {
    setLanguage(value);
    document.cookie = `relodoc_locale=${value}; Path=/; Max-Age=31536000; SameSite=Lax${location.protocol === "https:" ? "; Secure" : ""}`;
    try {
      localStorage.setItem("relodoc_locale", value);
    } catch {
      /* Cookie remains the SSR source of truth when storage is disabled. */
    }
  }, []);
  useEffect(() => {
    document.documentElement.lang = locale;
  }, [locale]);
  useEffect(() => {
    const sync = (e: StorageEvent) => {
      if (
        e.key === "relodoc_locale" &&
        (e.newValue === "ru" || e.newValue === "en")
      )
        setLocale(e.newValue);
    };
    window.addEventListener("storage", sync);
    return () => window.removeEventListener("storage", sync);
  }, [setLocale]);
  const value = useMemo<LanguageContext>(
    () => ({
      locale,
      setLocale,
      t: (s) => translate(s, locale),
      text: (v, field = "title") =>
        v.localization?.[locale]?.[field] ||
        translate(
          field === "title"
            ? v.title
            : field === "body"
              ? (v.instructions ?? v.description ?? "")
              : "",
          locale,
        ),
    }),
    [locale, setLocale],
  );
  return <Context.Provider value={value}>{children}</Context.Provider>;
}
export function useI18n() {
  const value = useContext(Context);
  if (!value) throw new Error("I18nProvider is required");
  return value;
}
export function LanguageSwitcher() {
  const { locale, setLocale } = useI18n();
  return (
    <div
      role="group"
      aria-label={locale === "ru" ? "Язык интерфейса" : "Interface language"}
      className="inline-flex shrink-0 rounded-lg border border-slate-200 bg-white p-1 text-sm"
    >
      {(["ru", "en"] as const).map((value) => (
        <button
          type="button"
          key={value}
          lang={value}
          aria-pressed={locale === value}
          onClick={() => setLocale(value)}
          className={`rounded-md px-3 py-1.5 font-semibold ${locale === value ? "bg-brand-700 text-white" : "text-slate-600"}`}
        >
          {value.toUpperCase()}
        </button>
      ))}
    </div>
  );
}
