CREATE TABLE telegram_accounts (
    telegram_user_id bigint PRIMARY KEY CHECK (telegram_user_id BETWEEN 1 AND 9007199254740991),
    user_id uuid NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    chat_id bigint CHECK (chat_id = telegram_user_id),
    language varchar(2) NOT NULL CHECK (language IN ('ru','en')),
    notifications_enabled boolean NOT NULL DEFAULT false,
    notifications_since timestamptz NOT NULL DEFAULT current_timestamp,
    linked_at timestamptz NOT NULL
);
CREATE TABLE telegram_login_nonces (
    fingerprint char(64) PRIMARY KEY CHECK (fingerprint ~ '^[0-9a-f]{64}$'),
    expires_at timestamptz NOT NULL
);
CREATE INDEX idx_telegram_nonce_expiry ON telegram_login_nonces(expires_at);
CREATE TABLE telegram_uploads (
    id varchar(24) PRIMARY KEY CHECK (id ~ '^[0-9a-f]{24}$'),
    telegram_user_id bigint NOT NULL REFERENCES telegram_accounts(telegram_user_id) ON DELETE CASCADE,
    file_id varchar(1024) NOT NULL,
    file_name varchar(200) NOT NULL,
    mime_type varchar(32) NOT NULL CHECK (mime_type IN ('application/pdf','image/jpeg','image/png')),
    item_id uuid REFERENCES checklist_items(id) ON DELETE RESTRICT,
    issued_on date,
    expires_on date,
    expires_at timestamptz NOT NULL,
    state varchar(16) NOT NULL CHECK (state IN ('CHOOSING','DATES','CONFIRM','IMPORTING','IMPORTED','FAILED')),
    document_id uuid REFERENCES documents(id) ON DELETE RESTRICT,
    CHECK (issued_on IS NULL OR expires_on IS NULL OR expires_on >= issued_on),
    CHECK (state = 'CHOOSING' OR item_id IS NOT NULL),
    CHECK (state <> 'IMPORTED' OR document_id IS NOT NULL)
);
CREATE UNIQUE INDEX uq_telegram_pending_upload ON telegram_uploads(telegram_user_id)
    WHERE state IN ('CHOOSING','DATES','CONFIRM');
CREATE INDEX idx_telegram_upload_expiry ON telegram_uploads(expires_at);
CREATE TABLE telegram_bot_state (
    id smallint PRIMARY KEY CHECK (id = 1),
    next_offset bigint NOT NULL DEFAULT 0 CHECK (next_offset >= 0)
);
INSERT INTO telegram_bot_state(id,next_offset) VALUES (1,0);
CREATE TABLE telegram_deliveries (
    notification_id uuid NOT NULL REFERENCES notifications(id) ON DELETE RESTRICT,
    telegram_user_id bigint NOT NULL REFERENCES telegram_accounts(telegram_user_id) ON DELETE CASCADE,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 8),
    next_attempt_at timestamptz NOT NULL,
    sent_at timestamptz,
    PRIMARY KEY(notification_id,telegram_user_id)
);
CREATE INDEX idx_telegram_delivery_due ON telegram_deliveries(next_attempt_at)
    WHERE sent_at IS NULL AND attempts < 8;
