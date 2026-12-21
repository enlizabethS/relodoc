import type { LocalizedContent } from "@/lib/i18n/provider";
import type { UUID, ISODate, ISODateTime } from "./api";
export type DocumentStatus = "DRAFT" | "UNDER_REVIEW" | "APPROVED" | "REJECTED";
export type ReviewDecision = "APPROVED" | "REJECTED";
export type DocumentMime = "application/pdf" | "image/jpeg" | "image/png";
export interface DocumentReviewRequest {
  decision: ReviewDecision;
  comment: string | null;
  version: number;
}
export interface DocumentReview {
  id: UUID;
  reviewerId: UUID;
  decision: ReviewDecision;
  comment: string | null;
  documentVersion: number;
  createdAt: ISODateTime;
}
export interface DocumentContext {
  caseId: UUID;
  caseTitle: string;
  countryCode: string;
  requirementTitle: string;
  requirementInstructions: string;
  ownerName: string;
  requirementLocalization: LocalizedContent;
}
export interface RelocationDocument {
  uploadRevision: number;
  issuedOn: string | null;
  id: UUID;
  checklistItemId: UUID;
  context: DocumentContext;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  sha256: string;
  expiresOn: ISODate | null;
  status: DocumentStatus;
  version: number | null;
  reviews: DocumentReview[];
}
