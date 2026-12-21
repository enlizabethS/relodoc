import type { RelocationCase } from "./relocation";
export interface PreparationView {
  relocationCase: RelocationCase;
  selfPreparedPercent: number;
  expertReviewedPercent: number;
}
export interface PreCheckReport {
  engine: "LOCAL" | "LOCAL_WITH_LLM";
  status: "PASS" | "WARNING" | "FAIL";
  usable: boolean;
  textCharacters: number;
  checkedAt: string;
  findings: {
    code: string;
    severity: "INFO" | "WARN" | "FAIL";
    ru: string;
    en: string;
  }[];
}
export interface PreCheckView {
  report: PreCheckReport | null;
  cloudAvailable: boolean;
}
export function preparedCase(view: PreparationView): RelocationCase {
  return {
    ...view.relocationCase,
    selfPreparedPercent: view.selfPreparedPercent,
    expertReviewedPercent: view.expertReviewedPercent,
  };
}
