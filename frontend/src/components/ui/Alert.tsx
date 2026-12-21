"use client";
import { translate, type Locale, useI18n } from "@/lib/i18n/provider";
import {
  createContext,
  useContext,
  useState,
  useCallback,
  useEffect,
  useRef,
  type ReactNode,
} from "react";
import { ZodError } from "zod";
import { ApiError } from "@/lib/api/api-error";
import { Button } from "./Button";
export function errorMessage(error: unknown, locale: Locale = "ru"): string {
  const t = (message: string) => translate(message, locale);
  if (error instanceof ZodError) {
    return error.issues
      .map((i) => {
        const known = t(i.message);
        if (
          known !== i.message ||
          (locale === "en" && !i.message.startsWith("Invalid input:"))
        )
          return known;
        if (i.code === "too_small")
          return locale === "ru"
            ? "Заполните поле и проверьте минимальную длину."
            : "Complete the field and check the minimum length.";
        if (i.code === "too_big")
          return locale === "ru"
            ? "Значение превышает допустимую длину."
            : "The value exceeds the allowed length.";
        return locale === "ru"
          ? "Проверьте заполнение полей и формат значений."
          : "Check the fields and value formats.";
      })
      .join(" ");
  }
  if (error instanceof ApiError) {
    const messages: Record<string, [string, string]> = {
      INVALID_CREDENTIALS: [
        "Неверная почта или пароль.",
        "Invalid email or password.",
      ],
      EMAIL_IN_USE: [
        "Эта почта уже зарегистрирована.",
        "This email is already registered.",
      ],
      CONFLICT: [
        "Действие недоступно: проверьте зависимости, лимиты и актуальность данных.",
        "Action unavailable: check prerequisites, quotas and whether the data is current.",
      ],
      AUTHENTICATION_REQUIRED: ["Войдите в аккаунт.", "Please sign in."],
      INVALID_TOKEN: [
        "Сессия истекла. Войдите снова.",
        "Your session expired. Sign in again.",
      ],
      TOKEN_REUSED: [
        "Сессия отозвана. Войдите снова.",
        "Session revoked. Sign in again.",
      ],
      ACCESS_DENIED: [
        "Недостаточно прав для этого действия.",
        "You do not have permission for this action.",
      ],
      CSRF_REJECTED: [
        "Не удалось подтвердить запрос. Обновите страницу.",
        "The request could not be verified. Reload the page.",
      ],
      RESOURCE_NOT_FOUND: [
        "Объект не найден или недоступен.",
        "This resource is missing or unavailable.",
      ],
      FILE_TOO_LARGE: [
        "Файл превышает допустимый размер.",
        "The file exceeds the allowed size.",
      ],
      UNSUPPORTED_FILE: [
        "Поддерживаются только PDF, JPG и PNG.",
        "Only PDF, JPG and PNG are supported.",
      ],
      INVALID_REQUEST: [
        "Проверьте поля и формат запроса.",
        "Check the fields and request format.",
      ],
    };
    const message = messages[error.problem.code ?? ""];
    return message
      ? message[locale === "ru" ? 0 : 1]
      : t("The request could not be completed.");
  }
  return t("Something went wrong. Please try again.");
}
export function Alert({
  children,
  retry,
}: {
  children: ReactNode;
  retry?: () => void;
}) {
  const { t } = useI18n();
  return (
    <div
      role="alert"
      className="rounded-xl border border-red-200 bg-red-50 p-4 text-red-800"
    >
      {typeof children === "string" ? t(children) : children}
      {retry && (
        <Button variant="secondary" onClick={retry}>
          {t("Try again")}
        </Button>
      )}
    </div>
  );
}
const ToastContext = createContext<((message: string) => void) | null>(null);
export function ToastProvider({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const [messages, setMessages] = useState<{ id: number; text: string }[]>([]);
  const counter = useRef(0);
  const timers = useRef<Set<ReturnType<typeof setTimeout>>>(new Set());
  const notify = useCallback((text: string) => {
    const id = ++counter.current;
    setMessages((m) => [...m.slice(-3), { id, text }]);
    const timer = setTimeout(() => {
      setMessages((m) => m.filter((x) => x.id !== id));
      timers.current.delete(timer);
    }, 6000);
    timers.current.add(timer);
  }, []);
  useEffect(
    () => () => {
      timers.current.forEach(clearTimeout);
    },
    [],
  );
  return (
    <ToastContext.Provider value={notify}>
      {children}
      <div
        aria-live="polite"
        aria-atomic="false"
        className="fixed right-4 bottom-20 z-50 grid max-w-sm gap-2 md:bottom-5"
      >
        {messages.map((m) => (
          <div
            role="status"
            className="rounded-xl bg-ink px-5 py-4 text-white shadow-xl"
            key={m.id}
          >
            {t(m.text)}
            <button
              className="ml-4"
              aria-label={t("Dismiss notification")}
              onClick={() => setMessages((v) => v.filter((x) => x.id !== m.id))}
            >
              ×
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}
export function useToast() {
  const toast = useContext(ToastContext);
  if (!toast) throw new Error("ToastProvider is required");
  return toast;
}
export function Pagination({
  page,
  totalPages,
  onChange,
}: {
  page: number;
  totalPages: number;
  onChange: (page: number) => void;
}) {
  const { t } = useI18n();
  return (
    <nav
      aria-label={t("Pagination")}
      className="flex items-center justify-between gap-3 py-5"
    >
      <Button
        variant="secondary"
        disabled={page === 0}
        onClick={() => onChange(page - 1)}
      >
        {t("Previous")}
      </Button>
      <span className="text-sm">
        {t("Page")} {page + 1}
        {t("of")} {Math.max(1, totalPages)}
      </span>
      <Button
        variant="secondary"
        disabled={page + 1 >= totalPages}
        onClick={() => onChange(page + 1)}
      >
        {t("Next")}
      </Button>
    </nav>
  );
}
