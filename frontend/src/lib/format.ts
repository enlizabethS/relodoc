import { translate, type Locale } from "@/lib/i18n/provider";
export function formatDate(
  value: string | null,
  locale: Locale = "ru",
): string {
  if (!value) return translate("No expiry", locale);
  const date = new Date(value.length === 10 ? value + "T00:00:00Z" : value);
  if (!Number.isFinite(date.getTime()))
    return translate("Invalid date", locale);
  return new Intl.DateTimeFormat(locale === "ru" ? "ru-RU" : "en-GB", {
    dateStyle: "medium",
    timeZone: "UTC",
  }).format(date);
}
export function formatBytes(bytes: number, locale: Locale = "ru"): string {
  if (bytes < 1024) return bytes + " " + translate("B", locale);
  if (bytes < 1024 * 1024)
    return (bytes / 1024).toFixed(1) + " " + translate("KiB", locale);
  return (bytes / (1024 * 1024)).toFixed(1) + " " + translate("MiB", locale);
}
export function daysUntil(value: string, now = new Date()): number {
  const expiry = Date.parse(value + "T00:00:00Z");
  const today = Date.UTC(
    now.getUTCFullYear(),
    now.getUTCMonth(),
    now.getUTCDate(),
  );
  return Math.floor((expiry - today) / 86400000);
}
