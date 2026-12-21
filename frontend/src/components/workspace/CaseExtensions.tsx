"use client";
import type { ReactNode } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { useCaseWorkspace } from "@/hooks/useCaseWorkspace";
import { WorkspaceContext } from "./WorkspaceContext";
import { CaseTimeline } from "./CaseTimeline";
import { FamilySettings } from "./FamilySettings";
import { ShareSettings } from "./ShareSettings";
import { Alert, errorMessage } from "@/components/ui/Alert";
import { Skeleton } from "@/components/ui/Skeleton";
export function CaseExtensions({
  caseId,
  archived,
  revision,
  children,
}: {
  caseId: string;
  archived: boolean;
  revision: string;
  children: ReactNode;
}) {
  const { locale } = useI18n();
  const q = useCaseWorkspace(caseId, revision);
  if (q.isPending) return <Skeleton />;
  if (q.isError)
    return (
      <Alert retry={() => void q.refetch()}>
        {errorMessage(q.error, locale)}
      </Alert>
    );
  return (
    <WorkspaceContext caseId={caseId} workspace={q.data}>
      <FamilySettings caseId={caseId} workspace={q.data} archived={archived} />
      <CaseTimeline timeline={q.data.timeline} />
      <ShareSettings caseId={caseId} archived={archived} />
      {children}
    </WorkspaceContext>
  );
}
