package com.relodoc.common.exception;

import com.relodoc.common.dto.FieldViolation;
import com.relodoc.common.web.ProblemResponseWriter;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private final ProblemResponseWriter writer;

    public GlobalExceptionHandler(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    private ResponseEntity<ProblemDetail> problem(ErrorCode c, HttpServletRequest r) {
        return ResponseEntity.status(c.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(writer.create(c, r.getRequestURI()));
    }

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ProblemDetail> application(ApplicationException e, HttpServletRequest r) {
        return problem(e.code(), r);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(
            MethodArgumentNotValidException e, HttpServletRequest r) {
        var p = writer.create(ErrorCode.INVALID_REQUEST, r.getRequestURI());
        p.setProperty(
                "fieldErrors",
                e.getBindingResult().getFieldErrors().stream()
                        .map(f -> new FieldViolation(f.getField(), f.getDefaultMessage()))
                        .toList());
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_PROBLEM_JSON).body(p);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        jakarta.validation.ConstraintViolationException.class,
        IllegalArgumentException.class
    })
    public ResponseEntity<ProblemDetail> bad(Exception e, HttpServletRequest r) {
        return problem(ErrorCode.INVALID_REQUEST, r);
    }

    @ExceptionHandler({
        OptimisticLockingFailureException.class,
        PessimisticLockingFailureException.class,
        DataIntegrityViolationException.class,
        IllegalStateException.class
    })
    public ResponseEntity<ProblemDetail> conflict(Exception e, HttpServletRequest r) {
        return problem(ErrorCode.CONFLICT, r);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> tooLarge(Exception e, HttpServletRequest r) {
        return problem(ErrorCode.FILE_TOO_LARGE, r);
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> missing(Exception e, HttpServletRequest r) {
        return problem(ErrorCode.RESOURCE_NOT_FOUND, r);
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> forbidden(Exception e, HttpServletRequest r) {
        return problem(ErrorCode.ACCESS_DENIED, r);
    }

    @ExceptionHandler({
        org.springframework.web.bind.MissingServletRequestParameterException.class,
        org.springframework.web.multipart.support.MissingServletRequestPartException.class
    })
    public ResponseEntity<ProblemDetail> missingInput(Exception e, HttpServletRequest r) {
        return problem(ErrorCode.INVALID_REQUEST, r);
    }

    @ExceptionHandler(org.springframework.web.ErrorResponseException.class)
    public ResponseEntity<ProblemDetail> framework(
            org.springframework.web.ErrorResponseException e, HttpServletRequest r) {
        return ResponseEntity.status(e.getStatusCode())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(e.getBody());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> unexpected(Exception e, HttpServletRequest r) {
        org.slf4j.LoggerFactory.getLogger(getClass())
                .error("Unhandled request failure: {}", e.getClass().getName());
        return problem(ErrorCode.INTERNAL_ERROR, r);
    }
}
