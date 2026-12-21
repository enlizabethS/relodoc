-- Preserve JPA optimistic versions; upload_revision is an independent per-item sequence.
ALTER TABLE checklist_items ADD COLUMN document_revision_counter integer NOT NULL DEFAULT 0 CHECK(document_revision_counter>=0);
ALTER TABLE documents ADD COLUMN upload_revision integer;
ALTER TABLE documents ADD COLUMN issued_on date;
WITH numbered AS (SELECT id,row_number() OVER(PARTITION BY checklist_item_id ORDER BY created_at,id)::integer AS revision FROM documents)
UPDATE documents d SET upload_revision=n.revision FROM numbered n WHERE n.id=d.id;
ALTER TABLE documents ALTER COLUMN upload_revision SET NOT NULL;
ALTER TABLE documents ADD CONSTRAINT ck_upload_revision_positive CHECK(upload_revision>0);
ALTER TABLE documents ADD CONSTRAINT uq_document_upload_revision UNIQUE(checklist_item_id,upload_revision);
UPDATE checklist_items i SET document_revision_counter=(SELECT COALESCE(max(d.upload_revision),0) FROM documents d WHERE d.checklist_item_id=i.id);
CREATE INDEX idx_document_current_revision ON documents(checklist_item_id,upload_revision DESC) WHERE deleted_at IS NULL;

-- Persist route display text so later template edits do not rename a case inventory.
ALTER TABLE relocation_cases ADD COLUMN route_localization jsonb NOT NULL DEFAULT '{"ru":{"title":"","body":"","note":""},"en":{"title":"","body":"","note":""}}'::jsonb;
UPDATE relocation_cases c SET route_localization=t.localization FROM requirement_templates t WHERE t.id=c.template_id;
