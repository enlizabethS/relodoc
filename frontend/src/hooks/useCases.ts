"use client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api, queryString } from "@/lib/api/http-client";
import { queryKeys } from "@/lib/api/query-keys";
import { preparedCase, type PreparationView } from "@/types/preparation";
import { useAuth } from "./useAuth";
import type { PageResponse, PageParams } from "@/types/api";
import type {
  RelocationCase,
  CaseStatus,
  CaseCreate,
  CaseUpdate,
  ChecklistUpdate,
  ChecklistItem,
} from "@/types/relocation";
export function useCases(params: PageParams & { status?: CaseStatus } = {}) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...queryKeys.cases, params],
    queryFn: async () => {
      const page = await api<PageResponse<RelocationCase>>(
        "/cases" + queryString({ ...params }),
      );
      return {
        ...page,
        content: await Promise.all(
          page.content.map(async (c) =>
            preparedCase(
              await api<PreparationView>(`/cases/${c.id}/preparation`),
            ),
          ),
        ),
      };
    },
    enabled: Boolean(user),
  });
}
export function useCase(id: string) {
  const { user } = useAuth();
  return useQuery({
    queryKey: queryKeys.case(id),
    refetchInterval: 60000,
    queryFn: async () =>
      preparedCase(
        await api<PreparationView>(
          `/cases/${encodeURIComponent(id)}/preparation`,
        ),
      ),
    enabled: Boolean(user && id),
  });
}
export function useCaseActions() {
  const client = useQueryClient();
  const changed = async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: queryKeys.cases }),
      client.invalidateQueries({ queryKey: queryKeys.dashboard }),
      client.invalidateQueries({ queryKey: queryKeys.notifications }),
    ]);
  };
  const create = useMutation({
    mutationFn: (body: CaseCreate) =>
      api<RelocationCase>("/cases", { method: "POST", json: body }),
    onSuccess: changed,
  });
  const update = useMutation({
    mutationFn: ({ id, body }: { id: string; body: CaseUpdate }) =>
      api<RelocationCase>("/cases/" + encodeURIComponent(id), {
        method: "PATCH",
        json: body,
      }),
    onSuccess: changed,
  });
  const complete = useMutation({
    mutationFn: async ({
      id,
      body,
      caseId,
    }: {
      id: string;
      body: ChecklistUpdate;
      caseId?: string | undefined;
    }) =>
      caseId
        ? api<PreparationView>(`/cases/${caseId}/preparation/items/${id}`, {
            method: "PATCH",
            json: body,
          })
        : api<ChecklistItem>("/checklist-items/" + encodeURIComponent(id), {
            method: "PATCH",
            json: body,
          }),
    onSuccess: changed,
  });
  return { create, update, complete };
}
