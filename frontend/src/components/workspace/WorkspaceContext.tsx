"use client";
import { createContext, useContext, type ReactNode } from "react";
import type { CaseWorkspace } from "@/types/workspace";
const Context = createContext<{
  caseId: string;
  workspace: CaseWorkspace;
} | null>(null);
export function WorkspaceContext({
  caseId,
  workspace,
  children,
}: {
  caseId: string;
  workspace: CaseWorkspace;
  children: ReactNode;
}) {
  return (
    <Context.Provider value={{ caseId, workspace }}>
      {children}
    </Context.Provider>
  );
}
export function useWorkspaceContext() {
  return useContext(Context);
}
