package com.relodoc.common.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "The request is invalid."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "The authentication token is invalid or expired."),
    TOKEN_REUSED(HttpStatus.UNAUTHORIZED, "The refresh session was revoked. Please sign in again."),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "Authentication is required."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "You do not have permission to perform this operation."),
    CSRF_REJECTED(HttpStatus.FORBIDDEN, "The request origin or CSRF token is invalid."),
    EMAIL_IN_USE(HttpStatus.CONFLICT, "An account with this email already exists."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "The requested resource was not found."),
    CONFLICT(
            HttpStatus.CONFLICT, "The resource changed or the operation conflicts with its state."),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "The uploaded file exceeds the allowed size."),
    UNSUPPORTED_FILE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "This file type is not supported."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed.");

    private final HttpStatus status;
    private final String detail;

    ErrorCode(HttpStatus status, String detail) {
        this.status = status;
        this.detail = detail;
    }

    public HttpStatus status() {
        return status;
    }

    public String detail() {
        return detail;
    }
}
