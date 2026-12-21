"use client";
import { useI18n } from "@/lib/i18n/provider";
import { NotificationList } from "@/components/notifications/NotificationList";
export default function Notifications() {
  const { t } = useI18n();
  return (
    <>
      <h1 className="page-title mb-3">{t("Notifications")}</h1>
      <p className="mb-8 text-slate-500">
        {t("Stay close to deadlines and document updates.")}
      </p>
      <NotificationList />
    </>
  );
}
