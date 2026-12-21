import type { LocalizedContent } from "@/lib/i18n/provider";
import type { RequirementKnowledge } from "./knowledge";
import type { UUID } from "./api";
export type CaseStatus = "ACTIVE" | "ARCHIVED";
export interface CaseIntake {
  location: "DESTINATION" | "CONSULAR";
  hasHousing: boolean;
  hasInsurance: boolean;
  hasFunding: boolean;
}
export interface Freshness {
  earliestSafeIssueDate: string | null;
  daysUntilSafeIssue: number | null;
  daysUntilSubmission: number | null;
  expiresBeforeSubmission: boolean;
}
export interface ChecklistItem {
  freshness: Freshness;
  stepType: "ACTION" | "DOCUMENT";
  phase: number;
  stepKey: string | null;
  localization: LocalizedContent;
  dependsOnItemId: UUID | null;
  dependsOnItemIds: UUID[];
  id: UUID;
  title: string;
  instructions: string;
  position: number;
  required: boolean;
  documentRequired: boolean;
  expiryRequired: boolean;
  knowledge: RequirementKnowledge;
  unmetDependencyPositions: number[];
  completed: boolean;
  version: number | null;
}
export interface ChecklistUpdate {
  completed: boolean;
  version: number;
}
export interface CaseCreate {
  intake: CaseIntake;
  templateId: UUID;
  title: string;
}
export interface CaseUpdate {
  targetSubmissionDate?: string | null;
  plannedSubmissionOn?: string | null;
  title: string;
  status: CaseStatus;
  version: number;
}
export interface RelocationCase {
  selfPreparedPercent?: number;
  expertReviewedPercent?: number;
  targetSubmissionDate: string | null;
  routeLocalization: LocalizedContent;
  intake: CaseIntake | null;
  id: UUID;
  title: string;
  countryCode: string;
  status: CaseStatus;
  plannedSubmissionOn: string | null;
  templateVersion: number;
  version: number | null;
  readiness: number;
  items: ChecklistItem[];
}
