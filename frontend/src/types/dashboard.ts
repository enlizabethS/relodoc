import type { RelocationCase } from "./relocation";
import type { RelocationDocument } from "./document";
export interface NextAction {
  localization: import("@/lib/i18n/provider").LocalizedContent;
  caseId: string;
  caseTitle: string;
  itemId: string;
  position: number;
  title: string;
  reason: string;
}
export interface DeadlineRisk {
  freshness: import("./relocation").Freshness;
  documentId: string;
  caseId: string;
  filename: string;
  expiresOn: string;
  plannedSubmissionOn: string | null;
  reason: string;
}
export interface Dashboard {
  nextActions: NextAction[];
  deadlineRisks: DeadlineRisk[];
  underReview: RelocationDocument[];
  cases: RelocationCase[];
  documentCounts: Record<string, number>;
  expiryWarnings: RelocationDocument[];
  unreadNotifications: number;
}
