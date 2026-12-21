"use client";
import { useI18n } from "@/lib/i18n/provider";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useAuth } from "@/hooks/useAuth";
export function Navigation() {
  const { t } = useI18n();
  const path = usePathname();
  const { user } = useAuth();
  const links = [
    ["/dashboard", t("Overview")],
    ["/cases", t("My cases")],
    ["/documents", t("Documents")],
    ["/notifications", t("Notifications")],
    ["/info", t("Info")],
    ...(user?.role === "ADMIN"
      ? [
          ["/admin/reviews", t("Review queue")],
          ...(!user?.demo ? [["/admin/templates", t("Templates")]] : []),
        ]
      : []),
  ];
  return (
    <>
      {links.map(([href, label]) => (
        <Link
          className={`nav-link ${path === href || path.startsWith(href + "/") ? "nav-active" : ""}`}
          aria-current={path === href ? "page" : undefined}
          key={href}
          href={href!}
        >
          {t(label!)}
        </Link>
      ))}
    </>
  );
}
export function Sidebar() {
  const { t } = useI18n();
  return (
    <aside className="hidden border-r border-slate-200 bg-white p-6 md:block">
      <Link href="/" className="mb-12 block text-2xl font-bold tracking-tight">
        ◈ Relodoc
      </Link>
      <p className="mb-4 text-xs font-bold uppercase tracking-widest text-slate-400">
        {t("Workspace")}
      </p>
      <nav className="grid gap-2" aria-label={t("Main navigation")}>
        <Navigation />
      </nav>
      <p className="mt-16 text-sm leading-relaxed text-slate-500">
        {t("A little more clarity.")}
        <br />
        {t("A lot less paperwork.")}
      </p>
    </aside>
  );
}
