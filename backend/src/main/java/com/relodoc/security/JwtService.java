package com.relodoc.security;

import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.user.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

@Service
public class JwtService {
    private final JwtProperties properties;
    private final Clock clock;
    private final SecretKey key;

    public JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.key =
                new SecretKeySpec(
                        Base64.getDecoder().decode(properties.secretBase64()), "HmacSHA512");
    }

    public String accessToken(User user) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        return builder(
                        user.getId(),
                        UUID.randomUUID(),
                        now,
                        now.plus(properties.accessTokenTtl()),
                        "access")
                .claim("role", user.getRole().name())
                .signWith(key, Jwts.SIG.HS512)
                .compact();
    }

    public String refreshToken(UUID userId, UUID tokenId, Instant issuedAt, Instant expiresAt) {
        return builder(userId, tokenId, issuedAt, expiresAt, "refresh")
                .signWith(key, Jwts.SIG.HS512)
                .compact();
    }

    private JwtBuilder builder(
            UUID userId, UUID tokenId, Instant issuedAt, Instant expiresAt, String purpose) {
        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(userId.toString())
                .id(tokenId.toString())
                .audience()
                .add("relodoc-" + purpose)
                .and()
                .claim("token_use", purpose)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt));
    }

    public ParsedToken parseAccess(String token) {
        return parse(token, "access");
    }

    public ParsedToken parseRefresh(String token) {
        return parse(token, "refresh");
    }

    private ParsedToken parse(String token, String purpose) {
        try {
            if (token == null || token.length() > 4096) {
                throw new IllegalArgumentException();
            }
            Claims claims =
                    Jwts.parser()
                            .verifyWith(key)
                            .clock(() -> Date.from(clock.instant()))
                            .requireIssuer(properties.issuer())
                            .requireAudience("relodoc-" + purpose)
                            .require("token_use", purpose)
                            .sig()
                            .clear()
                            .add(Jwts.SIG.HS512)
                            .and()
                            .build()
                            .parseSignedClaims(token)
                            .getPayload();
            Instant issued = Objects.requireNonNull(claims.getIssuedAt()).toInstant();
            Instant expiry = Objects.requireNonNull(claims.getExpiration()).toInstant();
            if (issued.isAfter(clock.instant().plusSeconds(30)) || !expiry.isAfter(issued)) {
                throw new IllegalArgumentException();
            }
            return new ParsedToken(
                    UUID.fromString(claims.getSubject()),
                    UUID.fromString(claims.getId()),
                    issued,
                    expiry);
        } catch (JwtException | IllegalArgumentException | NullPointerException ex) {
            throw new ApplicationException(ErrorCode.INVALID_TOKEN);
        }
    }

    public String hash(String token) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JDK", ex);
        }
    }

    public boolean hashMatches(String token, String expected) {
        return MessageDigest.isEqual(
                hash(token).getBytes(StandardCharsets.US_ASCII),
                expected.getBytes(StandardCharsets.US_ASCII));
    }

    public record ParsedToken(UUID userId, UUID tokenId, Instant issuedAt, Instant expiresAt) {}
}
