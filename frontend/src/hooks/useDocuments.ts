"use client";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api, apiResponse, queryString } from "@/lib/api/http-client";
import { queryKeys } from "@/lib/api/query-keys";
import { useAuth } from "./useAuth";
import { validateFile } from "@/lib/validators";
import type { PageResponse, PageParams } from "@/types/api";
import type {
  RelocationDocument,
  DocumentStatus,
  DocumentReviewRequest,
} from "@/types/document";
export function useDocuments(
  params: PageParams & {
    caseId?: string | undefined;
    status?: DocumentStatus;
  } = {},
) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...queryKeys.documents, params],
    queryFn: () =>
      api<PageResponse<RelocationDocument>>(
        "/documents" + queryString({ ...params }),
      ),
    enabled: Boolean(user),
  });
}
export function useDocumentHistory(itemId: string, page = 0, enabled = true) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...queryKeys.documents, "history", itemId, page],
    queryFn: () =>
      api<PageResponse<RelocationDocument>>(
        `/checklist-items/${encodeURIComponent(itemId)}/documents?page=${page}&size=20`,
      ),
    enabled: Boolean(user && itemId && enabled),
  });
}
export function useDocument(id: string) {
  const { user } = useAuth();
  return useQuery({
    queryKey: queryKeys.document(id),
    queryFn: () =>
      api<RelocationDocument>("/documents/" + encodeURIComponent(id)),
    enabled: Boolean(user && id),
  });
}
export function useReviewQueue(params: PageParams = {}) {
  const { user } = useAuth();
  return useQuery({
    queryKey: [...queryKeys.documents, "review", params],
    queryFn: () =>
      api<PageResponse<RelocationDocument>>(
        "/admin/documents" + queryString({ ...params }),
      ),
    enabled: user?.role === "ADMIN",
  });
}
export async function documentContent(
  id: string,
  expert = false,
  download = false,
): Promise<Blob> {
  const r = await apiResponse(
    (expert ? "/admin/documents/" : "/documents/") +
      encodeURIComponent(id) +
      "/content" +
      (download ? "?download=true" : ""),
  );
  return r.blob();
}
export function useDocumentActions() {
  const client = useQueryClient();
  const changed = async () => {
    await Promise.all(
      [
        queryKeys.documents,
        queryKeys.cases,
        queryKeys.dashboard,
        queryKeys.notifications,
      ].map((queryKey) => client.invalidateQueries({ queryKey })),
    );
  };
  const upload = useMutation({
    mutationFn: ({
      itemId,
      file,
      expiresOn,
      issuedOn,
      caseId,
    }: {
      itemId: string;
      caseId?: string | undefined;
      file: File;
      expiresOn?: string;
      issuedOn?: string;
    }) => {
      const error = validateFile(file);
      if (error) throw new Error(error);
      const form = new FormData();
      form.set("file", file);
      if (expiresOn) form.set("expiresOn", expiresOn);
      if (issuedOn) form.set("issuedOn", issuedOn);
      return api<RelocationDocument>(
        caseId
          ? `/cases/${caseId}/preparation/items/${itemId}/documents`
          : "/checklist-items/" + encodeURIComponent(itemId) + "/documents",
        { method: "POST", body: form },
      );
    },
    onSuccess: changed,
  });
  const submit = useMutation({
    mutationFn: (id: string) =>
      api<RelocationDocument>(
        "/documents/" + encodeURIComponent(id) + "/submit",
        { method: "POST" },
      ),
    onSuccess: changed,
  });
  const remove = useMutation({
    mutationFn: (id: string) =>
      api<void>("/documents/" + encodeURIComponent(id), { method: "DELETE" }),
    onSuccess: changed,
  });
  const review = useMutation({
    mutationFn: ({ id, body }: { id: string; body: DocumentReviewRequest }) =>
      api<RelocationDocument>(
        "/admin/documents/" + encodeURIComponent(id) + "/review",
        { method: "POST", json: body },
      ),
    onSuccess: changed,
  });
  return { upload, submit, remove, review };
}
