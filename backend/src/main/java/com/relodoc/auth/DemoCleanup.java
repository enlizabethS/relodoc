package com.relodoc.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemoCleanup {
    private final JdbcTemplate db;

    public DemoCleanup(JdbcTemplate db) {
        this.db = db;
    }

    @Scheduled(fixedDelayString = "${app.demo.cleanup-ms:600000}")
    @Transactional
    public void expired() {
        db.execute("SELECT public.cleanup_expired_demo()");
    }
}
