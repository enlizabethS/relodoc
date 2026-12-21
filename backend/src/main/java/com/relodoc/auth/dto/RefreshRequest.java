package com.relodoc.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Internal service input populated from the HttpOnly cookie, never an HTTP body contract. */
public record RefreshRequest(@NotBlank @Size(max = 4096) String token) {
    @Override
    public String toString() {
        return "RefreshRequest[token=REDACTED]";
    }
}
