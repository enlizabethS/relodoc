"use client";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/http-client";
import { queryKeys } from "@/lib/api/query-keys";
import type {
  CaseWorkspace,
  MemberRole,
  Legalization,
} from "@/types/workspace";
export const workspaceKey = (id: string) => ["case-workspace", id];
export function useCaseWorkspace(id: string, revision: string) {
  return useQuery({
    queryKey: [...workspaceKey(id), revision],
    queryFn: () => api<CaseWorkspace>(`/cases/${id}/workspace`),
    refetchInterval: 60000,
    enabled: Boolean(id),
  });
}
export function useWorkspaceActions(id: string) {
  const client = useQueryClient();
  const changed = async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: workspaceKey(id) }),
      client.invalidateQueries({ queryKey: queryKeys.cases }),
      client.invalidateQueries({ queryKey: queryKeys.dashboard }),
    ]);
  };
  const dates = useMutation({
    mutationFn: (body: {
      version: number;
      plannedArrivalDate: string | null;
      plannedMoveInDate: string | null;
    }) =>
      api<CaseWorkspace>(`/cases/${id}/travel-dates`, {
        method: "PATCH",
        json: body,
      }),
    onSuccess: changed,
  });
  const add = useMutation({
    mutationFn: (body: { role: MemberRole; displayName: string }) =>
      api<CaseWorkspace>(`/cases/${id}/members`, {
        method: "POST",
        json: body,
      }),
    onSuccess: changed,
  });
  const remove = useMutation({
    mutationFn: (memberId: string) =>
      api<CaseWorkspace>(`/cases/${id}/members/${memberId}`, {
        method: "DELETE",
      }),
    onSuccess: changed,
  });
  const legal = useMutation({
    mutationFn: ({
      itemId,
      ...body
    }: {
      itemId: string;
      version: number;
      apostilleDone: boolean;
      translationDone: boolean;
    }) =>
      api<Legalization>(`/checklist-items/${itemId}/legalization`, {
        method: "PATCH",
        json: body,
      }),
    onSuccess: changed,
  });
  return { dates, add, remove, legal };
}
