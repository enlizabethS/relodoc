import type { ReactNode } from "react";
export function EmptyState({
  title,
  children,
}: {
  title: string;
  children?: ReactNode;
}) {
  return (
    <div className="rounded-2xl border border-dashed border-slate-300 p-10 text-center">
      <div className="mb-3 text-3xl" aria-hidden="true">
        ◇
      </div>
      <h2 className="text-lg font-semibold">{title}</h2>
      <div className="mt-3 text-slate-600">{children}</div>
    </div>
  );
}
