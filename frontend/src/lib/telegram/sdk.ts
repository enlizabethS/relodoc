export interface TelegramWebApp {
  initData: string;
  version: string;
  colorScheme: "light" | "dark";
  themeParams: Record<string, string | undefined>;
  safeAreaInset?: Record<"top" | "bottom" | "left" | "right", number>;
  contentSafeAreaInset?: Record<"top" | "bottom" | "left" | "right", number>;
  ready: () => void;
  expand: () => void;
  requestFullscreen?: () => void;
  addToHomeScreen?: () => void;
  isVersionAtLeast: (version: string) => boolean;
  setHeaderColor: (color: string) => void;
  setBackgroundColor: (color: string) => void;
  onEvent: (event: string, handler: () => void) => void;
  offEvent: (event: string, handler: () => void) => void;
  BackButton: {
    show: () => void;
    hide: () => void;
    onClick: (fn: () => void) => void;
    offClick: (fn: () => void) => void;
  };
}
declare global {
  interface Window {
    Telegram?: { WebApp?: TelegramWebApp };
  }
}
let loading: Promise<TelegramWebApp | null> | undefined;
export function loadTelegram(): Promise<TelegramWebApp | null> {
  if (window.Telegram?.WebApp?.initData)
    return Promise.resolve(window.Telegram.WebApp);
  const hash = new URLSearchParams(location.hash.slice(1));
  let remembered = false;
  try {
    remembered = sessionStorage.getItem("relodoc_telegram_context") === "true";
  } catch {}
  if (
    (!hash.has("tgWebAppData") || !hash.has("tgWebAppVersion")) &&
    !remembered
  )
    return Promise.resolve(null);
  if (!loading)
    loading = new Promise((resolve) => {
      const s = document.createElement("script");
      s.src = "https://telegram.org/js/telegram-web-app.js?65";
      s.async = true;
      s.referrerPolicy = "no-referrer";
      const timer = setTimeout(() => resolve(null), 12000);
      s.onload = () => {
        clearTimeout(timer);
        const app = window.Telegram?.WebApp?.initData
          ? window.Telegram.WebApp
          : null;
        if (app) {
          try {
            sessionStorage.setItem("relodoc_telegram_context", "true");
          } catch {}
        }
        resolve(app);
      };
      s.onerror = () => {
        clearTimeout(timer);
        resolve(null);
      };
      document.head.appendChild(s);
    });
  return loading;
}
