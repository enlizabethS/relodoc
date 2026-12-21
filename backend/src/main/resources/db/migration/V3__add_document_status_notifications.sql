ALTER TABLE notifications DROP CONSTRAINT notifications_kind_check;
ALTER TABLE notifications ALTER COLUMN expires_on DROP NOT NULL;
ALTER TABLE notifications ADD COLUMN document_version bigint;
ALTER TABLE notifications ADD CONSTRAINT notifications_kind_check CHECK (kind IN ('EXPIRING_30_DAYS','EXPIRING_7_DAYS','EXPIRED','DOCUMENT_UNDER_REVIEW','DOCUMENT_APPROVED','DOCUMENT_REJECTED'));
ALTER TABLE notifications ADD CONSTRAINT notifications_payload_check CHECK ((kind IN ('EXPIRING_30_DAYS','EXPIRING_7_DAYS','EXPIRED') AND expires_on IS NOT NULL AND document_version IS NULL) OR (kind IN ('DOCUMENT_UNDER_REVIEW','DOCUMENT_APPROVED','DOCUMENT_REJECTED') AND document_version IS NOT NULL AND document_version > 0 AND expires_on IS NULL));
CREATE UNIQUE INDEX uq_notification_document_status_version ON notifications(document_id,document_version,kind) WHERE document_version IS NOT NULL;
