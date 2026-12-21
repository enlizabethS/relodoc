"use client";
import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api/http-client";
import { queryKeys } from "@/lib/api/query-keys";
import { useAuth } from "./useAuth";
import { preparedCase, type PreparationView } from "@/types/preparation";
import type { Dashboard } from "@/types/dashboard";
export function useDashboard() {
  const { user } = useAuth();
  return useQuery({
    queryKey: queryKeys.dashboard,
    refetchInterval: 60000,
    queryFn: async () => {
      const [data, views] = await Promise.all([
        api<Dashboard>("/dashboard"),
        api<PreparationView[]>("/dashboard/preparation"),
      ]);
      const cases = views.map(preparedCase);
      return {
        ...data,
        cases,
        nextActions: cases.flatMap((c) => {
          const i = c.items.find(
            (i) =>
              i.required && !i.completed && !i.unmetDependencyPositions.length,
          );
          return i
            ? [
                {
                  caseId: c.id,
                  caseTitle: c.title,
                  itemId: i.id,
                  position: i.position,
                  title: i.title,
                  localization: i.localization,
                  reason:
                    "Prepare this step independently; expert review is optional.",
                },
              ]
            : [];
        }),
      };
    },
    enabled: Boolean(user),
  });
}
