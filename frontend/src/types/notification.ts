import type { UUID, ISODate, ISODateTime } from "./api";
export type NotificationKind =
  | "EXPIRING_30_DAYS"
  | "EXPIRING_7_DAYS"
  | "EXPIRED"
  | "DOCUMENT_UNDER_REVIEW"
  | "DOCUMENT_APPROVED"
  | "DOCUMENT_REJECTED";
export interface Notification {
  id: UUID;
  documentId: UUID;
  kind: NotificationKind;
  expiresOn: ISODate | null;
  documentVersion: number | null;
  readAt: ISODateTime | null;
  createdAt: ISODateTime;
}
