package com.relodoc.common.exception;

import org.springframework.web.server.ResponseStatusException;

public class ApplicationException extends ResponseStatusException {
    private final ErrorCode code;

    public ApplicationException(ErrorCode code) {
        super(code.status(), code.detail());
        this.code = code;
        getBody().setProperty("code", code.name());
        getBody().setDetail(code.detail());
    }

    public ErrorCode code() {
        return code;
    }
}
