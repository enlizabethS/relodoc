package com.relodoc.auth;

import com.relodoc.auth.dto.RefreshRequest;
import com.relodoc.common.exception.ApplicationException;
import com.relodoc.common.exception.ErrorCode;
import com.relodoc.security.JwtProperties;
import com.relodoc.security.JwtService;
import com.relodoc.user.User;
import com.relodoc.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final JwtService jwt;
    private final JwtProperties properties;
    private final Clock clock;
    private final TransactionTemplate independentTransaction;

    public RefreshTokenService(
            RefreshTokenRepository tokens,
            UserRepository users,
            JwtService jwt,
            JwtProperties properties,
            Clock clock,
            PlatformTransactionManager transactionManager) {
        this.tokens = tokens;
        this.users = users;
        this.jwt = jwt;
        this.properties = properties;
        this.clock = clock;
        this.independentTransaction = new TransactionTemplate(transactionManager);
        this.independentTransaction.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.independentTransaction.setTimeout(15);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Grant createInitial(User user) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant deadline = now.plus(properties.refreshTokenTtl());
        UUID id = UUID.randomUUID();
        String token = jwt.refreshToken(user.getId(), id, now, deadline);
        tokens.saveAndFlush(new RefreshToken(id, user, id, jwt.hash(token), now, deadline));
        return new Grant(user, token, deadline);
    }

    public Grant rotate(RefreshRequest request) {
        JwtService.ParsedToken parsed = jwt.parseRefresh(request.token());
        Outcome outcome =
                independentTransaction.execute(
                        status -> {
                            // Lock user first in both rotation and logout: a reused predecessor
                            // cannot race a descendant rotation and leave an active family member.
                            User user = users.findByIdForUpdate(parsed.userId()).orElse(null);
                            if (user == null || !user.isEnabled()) {
                                return new Denied(ErrorCode.INVALID_TOKEN);
                            }
                            RefreshToken previous =
                                    tokens.findByIdForUpdate(parsed.tokenId()).orElse(null);
                            if (previous == null
                                    || !previous.getUser().getId().equals(user.getId())
                                    || !jwt.hashMatches(request.token(), previous.getTokenHash())) {
                                return new Denied(ErrorCode.INVALID_TOKEN);
                            }
                            Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
                            if (previous.getRevokedAt() != null
                                    || previous.getReplacedById() != null) {
                                tokens.revokeFamily(user.getId(), previous.getFamilyId(), now);
                                return new Denied(ErrorCode.TOKEN_REUSED);
                            }
                            if (!previous.getExpiresAt().isAfter(now)) {
                                return new Denied(ErrorCode.INVALID_TOKEN);
                            }
                            UUID replacementId = UUID.randomUUID();
                            String replacement =
                                    jwt.refreshToken(
                                            user.getId(),
                                            replacementId,
                                            now,
                                            previous.getExpiresAt());
                            tokens.saveAndFlush(
                                    new RefreshToken(
                                            replacementId,
                                            user,
                                            previous.getFamilyId(),
                                            jwt.hash(replacement),
                                            now,
                                            previous.getExpiresAt()));
                            previous.replaceBy(replacementId, now);
                            tokens.flush();
                            return new Accepted(
                                    new Grant(user, replacement, previous.getExpiresAt()));
                        });
        // TransactionTemplate has committed before a denial is raised to HTTP.
        if (outcome instanceof Accepted accepted) {
            return accepted.grant();
        }
        if (outcome instanceof Denied denied) {
            throw new ApplicationException(denied.code());
        }
        throw new IllegalStateException("Refresh transaction returned no outcome");
    }

    public void revoke(RefreshRequest request) {
        JwtService.ParsedToken parsed;
        try {
            parsed = jwt.parseRefresh(request.token());
        } catch (ApplicationException ex) {
            return;
        }
        independentTransaction.executeWithoutResult(
                status -> {
                    if (users.findByIdForUpdate(parsed.userId()).isEmpty()) {
                        return;
                    }
                    tokens.findByIdForUpdate(parsed.tokenId())
                            .filter(token -> token.getUser().getId().equals(parsed.userId()))
                            .filter(token -> jwt.hashMatches(request.token(), token.getTokenHash()))
                            .ifPresent(
                                    token ->
                                            tokens.revokeFamily(
                                                    parsed.userId(),
                                                    token.getFamilyId(),
                                                    clock.instant()));
                });
    }

    public record Grant(User user, String token, Instant expiresAt) {
        @Override
        public String toString() {
            return "RefreshGrant[token=REDACTED]";
        }
    }

    private sealed interface Outcome permits Accepted, Denied {}

    private record Accepted(Grant grant) implements Outcome {}

    private record Denied(ErrorCode code) implements Outcome {}
}
