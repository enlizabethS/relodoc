import type { ISODateTime, UUID } from "./api";
export type UserRole = "USER" | "ADMIN";
export interface CurrentUserResponse {
  demo: boolean;
  demoExpiresAt: string | null;
  id: UUID;
  email: string;
  displayName: string;
  role: UserRole;
  createdAt: ISODateTime;
}
export interface LoginRequest {
  email: string;
  password: string;
}
export interface RegisterRequest extends LoginRequest {
  displayName: string;
}
/** Backend-only DTO. BFF route handlers never serialize it to a browser. */
export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  refreshExpiresAt: ISODateTime;
  user: CurrentUserResponse;
}
export interface SessionResponse {
  user: CurrentUserResponse;
}
export interface CsrfResponse {
  token: string;
  headerName: string;
}
