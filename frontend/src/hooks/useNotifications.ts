"use client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api, queryString } from "@/lib/api/http-client";
import { queryKeys } from "@/lib/api/query-keys";
import { useAuth } from "./useAuth";
import type { PageResponse, PageParams } from "@/types/api";
import type { Notification } from "@/types/notification";
export function useNotifications(params: PageParams = {}) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...queryKeys.notifications, params],
    queryFn: () =>
      api<PageResponse<Notification>>(
        "/notifications" + queryString({ ...params }),
      ),
    enabled: Boolean(user),
  });
}
export function useReadNotification() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (id: string) =>
      api<Notification>("/notifications/" + encodeURIComponent(id) + "/read", {
        method: "PATCH",
      }),
    onSuccess: async () => {
      await Promise.all([
        client.invalidateQueries({ queryKey: queryKeys.notifications }),
        client.invalidateQueries({ queryKey: queryKeys.dashboard }),
      ]);
    },
  });
}
