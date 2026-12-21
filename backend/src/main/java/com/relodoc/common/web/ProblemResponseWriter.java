package com.relodoc.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.relodoc.common.exception.ErrorCode;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;

@Component
public class ProblemResponseWriter {
    private final ObjectMapper objectMapper;

    public ProblemResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ProblemDetail create(ErrorCode code, String requestUri) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), code.detail());
        problem.setTitle(code.status().getReasonPhrase());
        problem.setType(
                URI.create("urn:relodoc:error:" + code.name().toLowerCase(java.util.Locale.ROOT)));
        problem.setInstance(URI.create(requestUri));
        problem.setProperty("code", code.name());
        return problem;
    }

    public void write(HttpServletResponse response, ErrorCode code, String requestUri)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        objectMapper.writeValue(response.getOutputStream(), create(code, requestUri));
    }
}
