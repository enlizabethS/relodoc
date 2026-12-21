package com.relodoc.auth;

import com.relodoc.auth.dto.CurrentUserResponse;
import com.relodoc.auth.dto.LoginRequest;
import com.relodoc.auth.dto.RefreshRequest;
import com.relodoc.auth.dto.RegisterRequest;
import com.relodoc.auth.dto.TokenResponse;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.common.web.ProblemResponseWriter;
import com.relodoc.security.CorsProperties;
import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

@io.swagger.v3.oas.annotations.security.SecurityRequirements
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    public static final String REFRESH_COOKIE = "relodoc_refresh";
    public static final String COOKIE_PATH = "/api/v1/auth";
    private final AuthService auth;
    private final CorsProperties security;
    private final Clock clock;
    private final ProblemResponseWriter problems;

    public AuthController(
            AuthService auth,
            CorsProperties security,
            Clock clock,
            ProblemResponseWriter problems) {
        this.auth = auth;
        this.security = security;
        this.clock = clock;
        this.problems = problems;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(
            @Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        return respond(auth.register(request), response);
    }

    @PostMapping("/login")
    public TokenResponse login(
            @Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        return respond(auth.login(request), response);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String token,
            HttpServletResponse response) {
        if (token == null || token.isBlank()) {
            throw new ApplicationException(ErrorCode.INVALID_TOKEN);
        }
        return respond(auth.refresh(new RefreshRequest(token)), response);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String token,
            HttpServletResponse response) {
        if (token != null && !token.isBlank()) {
            auth.logout(new RefreshRequest(token));
        }
        clearCookie(response);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @GetMapping("/me")
    public CurrentUserResponse me(
            @CurrentUser RelodocPrincipal user, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return auth.currentUser(user.id());
    }

    TokenResponse respond(AuthService.Session session, HttpServletResponse response) {
        Duration age = Duration.between(clock.instant(), session.refreshExpiresAt());
        if (age.isNegative()) {
            age = Duration.ZERO;
        }
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), age).toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
        return session.response();
    }

    private ResponseCookie cookie(String value, Duration age) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(security.cookieSecure())
                .sameSite("Lax")
                .path(COOKIE_PATH)
                .maxAge(age)
                .build();
    }

    private void clearCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
    }

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ProblemDetail> applicationError(
            ApplicationException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (request.getRequestURI().endsWith("/refresh")
                && exception.getStatusCode().value() == 401) {
            clearCookie(response);
        }
        return problem(exception.code(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalidInput(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        ProblemDetail body = problems.create(ErrorCode.INVALID_REQUEST, request.getRequestURI());
        body.setProperty(
                "fieldErrors",
                exception.getBindingResult().getFieldErrors().stream()
                        .map(
                                error ->
                                        Map.of(
                                                "field",
                                                error.getField(),
                                                "message",
                                                error.getDefaultMessage() == null
                                                        ? "Invalid value"
                                                        : error.getDefaultMessage()))
                        .toList());
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> invalidJson(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        return problem(ErrorCode.INVALID_REQUEST, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> conflictingRegistration(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        return problem(
                request.getRequestURI().endsWith("/register")
                        ? ErrorCode.EMAIL_IN_USE
                        : ErrorCode.CONFLICT,
                request);
    }

    private ResponseEntity<ProblemDetail> problem(ErrorCode code, HttpServletRequest request) {
        return ResponseEntity.status(code.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(problems.create(code, request.getRequestURI()));
    }
}
