package com.relodoc.auth;

import com.relodoc.auth.dto.CurrentUserResponse;
import com.relodoc.auth.dto.LoginRequest;
import com.relodoc.auth.dto.RefreshRequest;
import com.relodoc.auth.dto.RegisterRequest;
import com.relodoc.auth.dto.TokenResponse;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.security.JwtProperties;
import com.relodoc.security.JwtService;
import com.relodoc.user.User;
import com.relodoc.user.UserRepository;
import com.relodoc.user.UserRole;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final RefreshTokenService refreshTokens;
    private final JwtService jwt;
    private final JwtProperties properties;
    private final String dummyHash;

    public AuthService(
            UserRepository users,
            PasswordEncoder passwords,
            RefreshTokenService refreshTokens,
            JwtService jwt,
            JwtProperties properties) {
        this.users = users;
        this.passwords = passwords;
        this.refreshTokens = refreshTokens;
        this.jwt = jwt;
        this.properties = properties;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public Session register(RegisterRequest request) {
        if (users.existsByEmail(request.email())) {
            throw new ApplicationException(ErrorCode.EMAIL_IN_USE);
        }
        User user =
                users.saveAndFlush(
                        new User(
                                request.email(),
                                passwords.encode(request.password()),
                                request.displayName(),
                                UserRole.USER));
        return session(refreshTokens.createInitial(user));
    }

    @Transactional
    public Session login(LoginRequest request) {
        User user = users.findByEmail(request.email()).orElse(null);
        boolean matches =
                passwords.matches(
                        request.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches || !user.isEnabled()) {
            throw new ApplicationException(ErrorCode.INVALID_CREDENTIALS);
        }
        return session(refreshTokens.createInitial(user));
    }

    public Session refresh(RefreshRequest request) {
        return session(refreshTokens.rotate(request));
    }

    public void logout(RefreshRequest request) {
        refreshTokens.revoke(request);
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(UUID id) {
        return users.findById(id)
                .filter(User::isEnabled)
                .map(CurrentUserResponse::from)
                .orElseThrow(() -> new ApplicationException(ErrorCode.INVALID_TOKEN));
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Session issueDemo(User user) {
        return session(refreshTokens.createInitial(user));
    }

    private Session session(RefreshTokenService.Grant grant) {
        TokenResponse response =
                new TokenResponse(
                        jwt.accessToken(grant.user()),
                        "Bearer",
                        properties.accessTokenTtl().toSeconds(),
                        grant.expiresAt(),
                        CurrentUserResponse.from(grant.user()));
        return new Session(response, grant.token(), grant.expiresAt());
    }

    public record Session(TokenResponse response, String refreshToken, Instant refreshExpiresAt) {
        @Override
        public String toString() {
            return "AuthSession[tokens=REDACTED]";
        }
    }
}
