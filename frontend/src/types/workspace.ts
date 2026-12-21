import type { RelocationCase } from "./relocation";
export type MemberRole = "PRIMARY" | "SPOUSE" | "CHILD";
export interface CaseMember {
  id: string;
  role: MemberRole;
  displayName: string;
  removedAt: string | null;
}
export interface Legalization {
  itemId: string;
  memberId: string | null;
  requiresApostille: boolean;
  apostilleDone: boolean;
  requiresTranslation: boolean;
  translationHintRu: string;
  translationHintEn: string;
  translationDone: boolean;
  version: number | null;
}
export interface TimelineEvent {
  kind:
    | "TODAY"
    | "SAFE_ISSUE"
    | "SUBMISSION"
    | "ARRIVAL"
    | "MOVE_IN"
    | "REGISTRATION";
  date: string;
  itemId: string | null;
  titleRu: string;
  titleEn: string;
}
export interface Timeline {
  today: string;
  events: TimelineEvent[];
  registrationSource: string | null;
  moveInAssumed: boolean;
}
export interface CaseWorkspace {
  plannedArrivalDate: string | null;
  plannedMoveInDate: string | null;
  version: number | null;
  members: CaseMember[];
  legalizations: Legalization[];
  timeline: Timeline;
}
export interface ShareLink {
  id: string;
  createdAt: string;
  expiresAt: string;
  revokedAt: string | null;
}
export interface SharedFile {
  id: string;
  checklistItemId: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  status: "DRAFT" | "UNDER_REVIEW" | "APPROVED" | "REJECTED";
  uploadRevision: number;
  expiresOn: string | null;
  reviews: {
    decision: "APPROVED" | "REJECTED";
    comment: string | null;
    createdAt: string;
  }[];
}
export interface SharedCase {
  selfPreparedPercent: number;
  expertReviewedPercent: number;
  relocationCase: RelocationCase;
  workspace: CaseWorkspace;
  documents: SharedFile[];
  expiresAt: string;
}
