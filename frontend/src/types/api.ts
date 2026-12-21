export type UUID = string;
export type ISODate = string;
export type ISODateTime = string;
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
export interface PageParams {
  page?: number;
  size?: number;
}
export type ErrorCode =
  | "INVALID_REQUEST"
  | "INVALID_CREDENTIALS"
  | "INVALID_TOKEN"
  | "TOKEN_REUSED"
  | "AUTHENTICATION_REQUIRED"
  | "ACCESS_DENIED"
  | "CSRF_REJECTED"
  | "EMAIL_IN_USE"
  | "RESOURCE_NOT_FOUND"
  | "CONFLICT"
  | "FILE_TOO_LARGE"
  | "UNSUPPORTED_FILE"
  | "INTERNAL_ERROR";
export interface FieldViolation {
  field: string;
  message: string | null;
}
export interface ProblemDetail {
  type?: string | undefined;
  title?: string | undefined;
  status: number;
  detail?: string | undefined;
  instance?: string | undefined;
  code?: ErrorCode | undefined;
  fieldErrors?: FieldViolation[] | undefined;
}
