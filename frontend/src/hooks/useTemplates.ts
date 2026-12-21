"use client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api, queryString } from "@/lib/api/http-client";
import { queryKeys } from "@/lib/api/query-keys";
import { useAuth } from "./useAuth";
import type { PageResponse, PageParams } from "@/types/api";
import type { RequirementTemplate, TemplateWrite } from "@/types/template";
export function useTemplates(params: PageParams = {}, admin = false) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...queryKeys.templates, admin, params],
    queryFn: () =>
      api<PageResponse<RequirementTemplate>>(
        (admin ? "/admin/templates" : "/templates") +
          queryString({ ...params }),
      ),
    enabled: Boolean(user && (!admin || user.role === "ADMIN")),
  });
}
export function useTemplate(id: string, admin = false) {
  const { user } = useAuth();
  return useQuery({
    queryKey: queryKeys.template(id, admin),
    queryFn: () =>
      api<RequirementTemplate>(
        (admin ? "/admin/templates/" : "/templates/") + encodeURIComponent(id),
      ),
    enabled: Boolean(user && id && (!admin || user.role === "ADMIN")),
  });
}
export function useTemplateActions() {
  const client = useQueryClient();
  const changed = () =>
    client.invalidateQueries({ queryKey: queryKeys.templates });
  const create = useMutation({
    mutationFn: (body: TemplateWrite) =>
      api<RequirementTemplate>("/admin/templates", {
        method: "POST",
        json: body,
      }),
    onSuccess: changed,
  });
  const update = useMutation({
    mutationFn: ({ id, body }: { id: string; body: TemplateWrite }) =>
      api<RequirementTemplate>("/admin/templates/" + encodeURIComponent(id), {
        method: "PUT",
        json: body,
      }),
    onSuccess: changed,
  });
  return { create, update };
}
