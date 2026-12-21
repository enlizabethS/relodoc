import { TelegramBridge } from "@/components/telegram/TelegramBridge";
import "@/components/telegram/telegram.css";
import { cookies } from "next/headers";
import { PwaRegistration } from "@/components/marketing/PwaRegistration";
import type { Viewport } from "next";
import type { Metadata } from "next";
import type { ReactNode } from "react";
import { AppProviders } from "@/components/providers/AppProviders";
import "./globals.css";
export const viewport: Viewport = { themeColor: "#0f5132" };
export const metadata: Metadata = {
  applicationName: "Relodoc",
  other: { "apple-mobile-web-app-capable": "yes" },
  appleWebApp: { capable: true, title: "Relodoc", statusBarStyle: "default" },
  icons: { apple: "/icons/apple-touch-icon.png" },
  title: { default: "Relodoc", template: "%s · Relodoc" },
  description: "Your relocation documents, organized and ready.",
};
export default async function RootLayout({
  children,
}: {
  children: ReactNode;
}) {
  const locale =
    (await cookies()).get("relodoc_locale")?.value === "en" ? "en" : "ru";
  return (
    <html lang={locale}>
      <body>
        <AppProviders initialLocale={locale}>
          <TelegramBridge />
          {children}
        </AppProviders>
        <PwaRegistration />
      </body>
    </html>
  );
}
