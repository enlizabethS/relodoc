package com.relodoc.auth;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.relodoc.auth.dto.*;
import com.relodoc.common.exception.*;
import com.relodoc.security.*;
import com.relodoc.user.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Test
    void duplicateRegistrationDoesNotHashOrIssueTokens() {
        var u = mock(UserRepository.class);
        var p = mock(PasswordEncoder.class);
        var r = mock(RefreshTokenService.class);
        var jwt = mock(JwtService.class);
        var cfg =
                new JwtProperties("unused", "relodoc", Duration.ofMinutes(15), Duration.ofDays(7));
        var s = new AuthService(u, p, r, jwt, cfg);
        when(u.existsByEmail("a@b.test")).thenReturn(true);
        assertThatThrownBy(
                        () ->
                                s.register(
                                        new RegisterRequest("a@b.test", "A long password", "Name")))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(r, jwt);
    }

    @Test
    void disabledAccountCannotLogin() {
        var u = mock(UserRepository.class);
        var p = mock(PasswordEncoder.class);
        var r = mock(RefreshTokenService.class);
        var s =
                new AuthService(
                        u,
                        p,
                        r,
                        mock(JwtService.class),
                        new JwtProperties(
                                "unused", "relodoc", Duration.ofMinutes(15), Duration.ofDays(7)));
        User user = new User("a@b.test", "hash", "Name", UserRole.USER);
        user.setEnabled(false);
        when(u.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(p.matches("password", "hash")).thenReturn(true);
        assertThatThrownBy(() -> s.login(new LoginRequest(user.getEmail(), "password")))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(r);
    }

    @Test
    void replayRevocationCommitsBeforeException() {
        var repo = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var jwt = mock(JwtService.class);
        var tm = mock(PlatformTransactionManager.class);
        var status = new SimpleTransactionStatus();
        when(tm.getTransaction(any())).thenReturn(status);
        UUID uid = UUID.randomUUID(), id = UUID.randomUUID();
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        User user = mock(User.class);
        when(user.getId()).thenReturn(uid);
        when(user.isEnabled()).thenReturn(true);
        var token =
                new RefreshToken(id, user, id, "hash", now.minusSeconds(60), now.plusSeconds(3600));
        token.replaceBy(UUID.randomUUID(), now.minusSeconds(1));
        when(jwt.parseRefresh("raw"))
                .thenReturn(
                        new JwtService.ParsedToken(
                                uid, id, now.minusSeconds(60), now.plusSeconds(3600)));
        when(jwt.hashMatches("raw", "hash")).thenReturn(true);
        when(users.findByIdForUpdate(uid)).thenReturn(Optional.of(user));
        when(repo.findByIdForUpdate(id)).thenReturn(Optional.of(token));
        var service =
                new RefreshTokenService(
                        repo,
                        users,
                        jwt,
                        new JwtProperties(
                                "unused", "relodoc", Duration.ofMinutes(15), Duration.ofDays(7)),
                        Clock.fixed(now, ZoneOffset.UTC),
                        tm);
        assertThatThrownBy(() -> service.rotate(new RefreshRequest("raw")))
                .isInstanceOfSatisfying(
                        ApplicationException.class,
                        e -> assertThat(e.code()).isEqualTo(ErrorCode.TOKEN_REUSED));
        var order = inOrder(repo, tm);
        order.verify(repo).revokeFamily(uid, id, now);
        order.verify(tm).commit(status);
        verify(tm, never()).rollback(any());
    }

    @Test
    void rotationPreservesDeadlineAndLinksReplacement() {
        var repo = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var jwt = mock(JwtService.class);
        var tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        Instant now = Instant.parse("2026-01-01T00:00:00Z"), expiry = now.plusSeconds(7200);
        UUID uid = UUID.randomUUID(), id = UUID.randomUUID();
        User user = mock(User.class);
        when(user.getId()).thenReturn(uid);
        when(user.isEnabled()).thenReturn(true);
        var old = new RefreshToken(id, user, id, "hash", now.minusSeconds(10), expiry);
        when(jwt.parseRefresh("old"))
                .thenReturn(new JwtService.ParsedToken(uid, id, now.minusSeconds(10), expiry));
        when(jwt.hashMatches("old", "hash")).thenReturn(true);
        when(users.findByIdForUpdate(uid)).thenReturn(Optional.of(user));
        when(repo.findByIdForUpdate(id)).thenReturn(Optional.of(old));
        when(jwt.refreshToken(eq(uid), any(), eq(now), eq(expiry))).thenReturn("replacement");
        when(jwt.hash("replacement")).thenReturn("new-hash");
        var service =
                new RefreshTokenService(
                        repo,
                        users,
                        jwt,
                        new JwtProperties(
                                "unused", "relodoc", Duration.ofMinutes(15), Duration.ofDays(7)),
                        Clock.fixed(now, ZoneOffset.UTC),
                        tm);
        var grant = service.rotate(new RefreshRequest("old"));
        assertThat(grant.expiresAt()).isEqualTo(expiry);
        assertThat(old.getReplacedById()).isNotNull();
        verify(repo)
                .saveAndFlush(
                        argThat(
                                t ->
                                        t.getId().equals(old.getReplacedById())
                                                && t.getFamilyId().equals(id)
                                                && t.getExpiresAt().equals(expiry)));
        verify(tm).commit(any());
    }
}
