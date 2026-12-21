CREATE TABLE users (
    id uuid PRIMARY KEY,
    email varchar(254) NOT NULL UNIQUE CHECK (email = lower(btrim(email)) AND email <> ''),
    password_hash varchar(100) NOT NULL CHECK (password_hash <> ''),
    display_name varchar(100) NOT NULL CHECK (display_name = btrim(display_name) AND display_name <> ''),
    role varchar(16) NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0)
);
CREATE TABLE refresh_tokens (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    family_id uuid NOT NULL,
    token_hash char(64) NOT NULL UNIQUE CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    issued_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL CHECK (expires_at > issued_at),
    revoked_at timestamptz,
    replaced_by_id uuid UNIQUE REFERENCES refresh_tokens(id) ON DELETE RESTRICT,
    CHECK (replaced_by_id IS NULL OR (replaced_by_id <> id AND revoked_at IS NOT NULL))
);
CREATE INDEX idx_refresh_user_family ON refresh_tokens(user_id, family_id);
CREATE INDEX idx_refresh_expiry ON refresh_tokens(expires_at);
CREATE TABLE requirement_templates (
    id uuid PRIMARY KEY,
    country_code char(2) NOT NULL CHECK (country_code ~ '^[A-Z]{2}$'),
    title varchar(160) NOT NULL CHECK (btrim(title) <> ''),
    description varchar(4000) NOT NULL DEFAULT '',
    published boolean NOT NULL DEFAULT false,
    archived_at timestamptz,
    created_by uuid REFERENCES users(id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    CHECK (archived_at IS NULL OR NOT published)
);
CREATE INDEX idx_template_public_country ON requirement_templates(country_code, published) WHERE archived_at IS NULL;
CREATE TABLE template_items (
    id uuid PRIMARY KEY,
    template_id uuid NOT NULL REFERENCES requirement_templates(id) ON DELETE RESTRICT,
    title varchar(160) NOT NULL CHECK (btrim(title) <> ''),
    instructions varchar(4000) NOT NULL DEFAULT '',
    position integer NOT NULL CHECK (position > 0),
    required boolean NOT NULL DEFAULT true,
    document_required boolean NOT NULL DEFAULT true,
    expiry_required boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    CHECK (NOT expiry_required OR document_required),
    CONSTRAINT uq_template_item_position UNIQUE(template_id, position) DEFERRABLE INITIALLY DEFERRED
);
CREATE TABLE relocation_cases (
    id uuid PRIMARY KEY,
    owner_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    template_id uuid NOT NULL REFERENCES requirement_templates(id) ON DELETE RESTRICT,
    template_version bigint NOT NULL CHECK (template_version >= 0),
    title varchar(160) NOT NULL CHECK (btrim(title) <> ''),
    country_code char(2) NOT NULL CHECK (country_code ~ '^[A-Z]{2}$'),
    status varchar(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0)
);
CREATE INDEX idx_case_owner_status_created ON relocation_cases(owner_id, status, created_at DESC);
CREATE TABLE checklist_items (
    id uuid PRIMARY KEY,
    case_id uuid NOT NULL REFERENCES relocation_cases(id) ON DELETE RESTRICT,
    source_template_item_id uuid REFERENCES template_items(id) ON DELETE SET NULL,
    title varchar(160) NOT NULL CHECK (btrim(title) <> ''),
    instructions varchar(4000) NOT NULL DEFAULT '',
    position integer NOT NULL CHECK (position > 0),
    required boolean NOT NULL,
    document_required boolean NOT NULL,
    expiry_required boolean NOT NULL,
    manually_completed boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    CHECK (NOT expiry_required OR document_required),
    CHECK (NOT document_required OR NOT manually_completed),
    CONSTRAINT uq_checklist_position UNIQUE(case_id, position)
);
CREATE TABLE documents (
    id uuid PRIMARY KEY,
    checklist_item_id uuid NOT NULL REFERENCES checklist_items(id) ON DELETE RESTRICT,
    uploaded_by uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    storage_key varchar(512) NOT NULL UNIQUE CHECK (btrim(storage_key) <> ''),
    original_filename varchar(255) NOT NULL CHECK (btrim(original_filename) <> ''),
    content_type varchar(100) NOT NULL CHECK (content_type IN ('application/pdf','image/jpeg','image/png')),
    size_bytes bigint NOT NULL CHECK (size_bytes > 0),
    sha256 char(64) NOT NULL CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    expires_on date,
    status varchar(24) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','UNDER_REVIEW','APPROVED','REJECTED')),
    deleted_at timestamptz,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0)
);
CREATE INDEX idx_document_item_status ON documents(checklist_item_id, status) WHERE deleted_at IS NULL;
CREATE INDEX idx_document_review_queue ON documents(status, created_at) WHERE deleted_at IS NULL;
CREATE INDEX idx_document_expiry ON documents(expires_on) WHERE deleted_at IS NULL AND expires_on IS NOT NULL;
CREATE TABLE document_reviews (
    id uuid PRIMARY KEY,
    document_id uuid NOT NULL REFERENCES documents(id) ON DELETE RESTRICT,
    reviewer_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    decision varchar(16) NOT NULL CHECK (decision IN ('APPROVED','REJECTED')),
    comment varchar(2000),
    document_version bigint NOT NULL CHECK (document_version > 0),
    created_at timestamptz NOT NULL,
    CHECK (decision <> 'REJECTED' OR (comment IS NOT NULL AND btrim(comment) <> '')),
    CONSTRAINT uq_review_document_version UNIQUE(document_id, document_version)
);
CREATE INDEX idx_review_document_time ON document_reviews(document_id, created_at DESC);
CREATE TABLE notifications (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    document_id uuid NOT NULL REFERENCES documents(id) ON DELETE RESTRICT,
    kind varchar(32) NOT NULL CHECK (kind IN ('EXPIRING_30_DAYS','EXPIRING_7_DAYS','EXPIRED')),
    expires_on date NOT NULL,
    read_at timestamptz,
    created_at timestamptz NOT NULL,
    CONSTRAINT uq_notification_document_expiry_kind UNIQUE(document_id, expires_on, kind)
);
CREATE INDEX idx_notification_user_time ON notifications(user_id, created_at DESC);
CREATE INDEX idx_notification_user_unread ON notifications(user_id, created_at DESC) WHERE read_at IS NULL;
CREATE TABLE storage_deletion_tasks (
    id uuid PRIMARY KEY,
    document_id uuid UNIQUE REFERENCES documents(id) ON DELETE RESTRICT,
    storage_key varchar(512) NOT NULL UNIQUE CHECK (btrim(storage_key) <> ''),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at timestamptz NOT NULL,
    last_error varchar(500),
    created_at timestamptz NOT NULL
);
CREATE INDEX idx_storage_deletion_due ON storage_deletion_tasks(next_attempt_at, created_at);

-- Default table grants were installed by the PostgreSQL initialization script.
-- The application must not change migration history or historical decisions.
REVOKE ALL ON TABLE flyway_schema_history FROM "${application_role}";
REVOKE UPDATE, DELETE ON TABLE document_reviews FROM "${application_role}";
