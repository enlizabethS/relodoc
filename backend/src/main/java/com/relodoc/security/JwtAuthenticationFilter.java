package com.relodoc.security;

import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.common.web.ProblemResponseWriter;
import com.relodoc.user.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final UserRepository users;
    private final CorsProperties cors;
    private final ProblemResponseWriter problems;

    public JwtAuthenticationFilter(
            JwtService jwt,
            UserRepository users,
            CorsProperties cors,
            ProblemResponseWriter problems) {
        this.jwt = jwt;
        this.users = users;
        this.cors = cors;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean authWrite =
                path.startsWith("/api/v1/auth/")
                        && !List.of("GET", "HEAD", "OPTIONS").contains(request.getMethod());
        if (authWrite && !cors.permits(request.getHeader("Origin"))) {
            problems.write(response, ErrorCode.CSRF_REJECTED, request.getRequestURI());
            return;
        }
        String header = request.getHeader("Authorization");
        boolean publicAuth = path.startsWith("/api/v1/auth/") && !path.equals("/api/v1/auth/me");
        if (header != null && !publicAuth) {
            try {
                if (!header.startsWith("Bearer ")) {
                    throw new ApplicationException(ErrorCode.INVALID_TOKEN);
                }
                JwtService.ParsedToken parsed = jwt.parseAccess(header.substring(7));
                var user =
                        users.findById(parsed.userId())
                                .filter(value -> value.isEnabled())
                                .orElseThrow(
                                        () -> new ApplicationException(ErrorCode.INVALID_TOKEN));
                if (user.isDemo()
                        && path.startsWith("/api/v1/admin/")
                        && !path.startsWith("/api/v1/admin/documents")) {
                    throw new ApplicationException(ErrorCode.ACCESS_DENIED);
                }
                var principal = RelodocPrincipal.from(user);
                var authentication =
                        new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(
                                        new SimpleGrantedAuthority(
                                                "ROLE_" + user.getRole().name())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ApplicationException ex) {
                SecurityContextHolder.clearContext();
                problems.write(response, ex.code(), request.getRequestURI());
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
