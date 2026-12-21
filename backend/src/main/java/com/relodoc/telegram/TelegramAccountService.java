package com.relodoc.telegram;

import com.relodoc.auth.*;
import com.relodoc.auth.dto.*;
import com.relodoc.common.exception.*;
import com.relodoc.security.*;
import com.relodoc.user.*;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

@Service
public class TelegramAccountService {
    private final JdbcTemplate db;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final TelegramInitDataValidator validator;
    private final RefreshTokenService refresh;
    private final JwtService jwt;
    private final JwtProperties properties;
    private final Clock clock;

    public TelegramAccountService(
            JdbcTemplate db,
            UserRepository u,
            PasswordEncoder p,
            TelegramInitDataValidator v,
            RefreshTokenService r,
            JwtService j,
            JwtProperties props,
            Clock c) {
        this.db = db;
        users = u;
        passwords = p;
        validator = v;
        refresh = r;
        jwt = j;
        properties = props;
        clock = c;
    }

    private void lock(long id) {
        db.queryForObject("select pg_advisory_xact_lock(?)", Object.class, id);
    }

    private void consume(TelegramInitDataValidator.Identity i) {
        db.update(
                "delete from telegram_login_nonces where expires_at < ?",
                java.sql.Timestamp.from(clock.instant()));
        if (db.update(
                        "insert into telegram_login_nonces(fingerprint,expires_at) values (?,?) on"
                                + " conflict do nothing",
                        i.fingerprint(),
                        java.sql.Timestamp.from(clock.instant().plusSeconds(360)))
                != 1) throw new ApplicationException(ErrorCode.INVALID_TOKEN);
    }

    @Transactional
    public AuthService.Session login(String raw) {
        var i = validator.validate(raw);
        lock(i.id());
        consume(i);
        var owner = knownOwner(i.id());
        User u;
        if (owner == null) {
            u =
                    users.saveAndFlush(
                            new User(
                                    "tg-" + UUID.randomUUID() + "@telegram.relodoc.invalid",
                                    passwords.encode(
                                            UUID.randomUUID() + UUID.randomUUID().toString()),
                                    i.name(),
                                    UserRole.USER));
            db.update(
                    "insert into telegram_accounts(telegram_user_id,user_id,language,linked_at)"
                            + " values (?,?,?,?)",
                    i.id(),
                    u.getId(),
                    i.language(),
                    java.sql.Timestamp.from(clock.instant()));
        } else
            u =
                    users.findById(owner)
                            .filter(User::isEnabled)
                            .orElseThrow(() -> new ApplicationException(ErrorCode.ACCESS_DENIED));
        var grant = refresh.createInitial(u);
        return new AuthService.Session(
                new TokenResponse(
                        jwt.accessToken(u),
                        "Bearer",
                        properties.accessTokenTtl().toSeconds(),
                        grant.expiresAt(),
                        CurrentUserResponse.from(u)),
                grant.token(),
                grant.expiresAt());
    }

    @Transactional
    public void link(UUID user, String raw) {
        var i = validator.validate(raw);
        lock(i.id());
        var u =
                users.findByIdForUpdate(user)
                        .filter(User::isEnabled)
                        .filter(x -> !x.isDemo())
                        .orElseThrow(() -> new ApplicationException(ErrorCode.ACCESS_DENIED));
        UUID existing = knownOwner(i.id());
        if (existing != null && !existing.equals(user))
            throw new ApplicationException(ErrorCode.CONFLICT);
        consume(i);
        var linked =
                db.queryForList(
                        "select telegram_user_id from telegram_accounts where user_id=?",
                        Long.class,
                        user);
        if (!linked.isEmpty() && linked.getFirst() != i.id())
            throw new ApplicationException(ErrorCode.CONFLICT);
        db.update(
                "insert into telegram_accounts(telegram_user_id,user_id,language,linked_at) values"
                        + " (?,?,?,?) on conflict(telegram_user_id) do nothing",
                i.id(),
                u.getId(),
                i.language(),
                java.sql.Timestamp.from(clock.instant()));
    }

    private UUID knownOwner(long id) {
        var list =
                db.queryForList(
                        "select user_id from telegram_accounts where telegram_user_id=?",
                        UUID.class,
                        id);
        return list.isEmpty() ? null : list.getFirst();
    }

    public UUID owner(long id) {
        var list =
                db.queryForList(
                        "select a.user_id from telegram_accounts a join users u on u.id=a.user_id"
                            + " where a.telegram_user_id=? and u.enabled=true and u.demo_group_id"
                            + " is null",
                        UUID.class,
                        id);
        return list.isEmpty() ? null : list.getFirst();
    }

    @Transactional
    public void disconnect(UUID owner) {
        if (users.findById(owner).orElseThrow().getEmail().endsWith("@telegram.relodoc.invalid"))
            throw new ApplicationException(ErrorCode.CONFLICT);
        db.update(
                "delete from telegram_uploads where telegram_user_id in (select telegram_user_id"
                        + " from telegram_accounts where user_id=?)",
                owner);
        db.update("delete from telegram_accounts where user_id=?", owner);
    }
}
