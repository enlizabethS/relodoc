"use client";
import { useI18n } from "@/lib/i18n/provider";
import { formatDate } from "@/lib/format";
import type { Timeline } from "@/types/workspace";
export function CaseTimeline({ timeline }: { timeline: Timeline }) {
  const { t, locale } = useI18n();
  return (
    <section className="my-6 rounded-2xl border bg-white p-5">
      <h2 className="text-xl font-semibold">
        {t("Filing and arrival timeline")}
      </h2>
      <p className="my-3 text-sm text-slate-600">
        {t(
          "Safe issue windows use each requirement's actual days or calendar months. No blanket 90-day rule is applied.",
        )}
      </p>
      <ol className="ml-2 border-l-2 border-brand-200 pl-5">
        {timeline.events.map((e, index) => (
          <li key={`${e.kind}-${e.itemId ?? index}`} className="relative py-3">
            <span className="absolute -left-[27px] top-5 h-3 w-3 rounded-full bg-brand-600" />
            <p className="text-xs font-semibold text-brand-700">
              {formatDate(e.date, locale)} · {t(e.kind)}
            </p>
            {e.itemId ? (
              <a
                className="break-words font-medium underline"
                href={`#item-${e.itemId}`}
              >
                {locale === "ru" ? e.titleRu : e.titleEn}
              </a>
            ) : (
              <p className="font-medium">
                {locale === "ru" ? e.titleRu : e.titleEn}
              </p>
            )}
            {e.date < timeline.today && e.kind !== "TODAY" && (
              <span className="ml-2 inline-block text-xs text-slate-500">
                {t("Date has passed")}
              </span>
            )}
          </li>
        ))}
      </ol>
      {timeline.moveInAssumed && (
        <p className="mt-4 text-sm text-amber-900">
          {t(
            "The move-in date currently equals arrival. Set the actual planned move-in date if different.",
          )}
        </p>
      )}
      {timeline.registrationSource && (
        <>
          <p className="mt-3 text-sm text-slate-600">
            {t(
              "Registration runs from taking up accommodation, not crossing the border. This conservative calendar deadline applies no weekend or holiday extension: file earlier and confirm local arrangements with the authority.",
            )}
          </p>
          <a
            className="mt-2 inline-block text-sm text-brand-700 underline"
            href={timeline.registrationSource}
            target="_blank"
            rel="noreferrer"
          >
            {t("Official source")}
          </a>
        </>
      )}
    </section>
  );
}
