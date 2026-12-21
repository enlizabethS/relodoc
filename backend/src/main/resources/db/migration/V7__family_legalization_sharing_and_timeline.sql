-- Stage 11 is additive. V1-V6 are immutable.
ALTER TABLE relocation_cases ADD COLUMN planned_arrival_date date;
ALTER TABLE relocation_cases ADD COLUMN planned_move_in_date date;
CREATE TABLE case_members (
 id uuid PRIMARY KEY,
 case_id uuid NOT NULL REFERENCES relocation_cases(id) ON DELETE CASCADE,
 role varchar(16) NOT NULL CHECK(role IN ('PRIMARY','SPOUSE','CHILD')),
 display_name varchar(100) NOT NULL CHECK(btrim(display_name)<>''),
 removed_at timestamptz,
 created_at timestamptz NOT NULL,
 updated_at timestamptz NOT NULL,
 version bigint NOT NULL DEFAULT 0 CHECK(version>=0),
 UNIQUE(case_id,id),
 CHECK(role<>'PRIMARY' OR removed_at IS NULL)
);
CREATE UNIQUE INDEX uq_case_primary_member ON case_members(case_id) WHERE role='PRIMARY';
CREATE INDEX idx_case_members_case ON case_members(case_id);
INSERT INTO case_members(id,case_id,role,display_name,created_at,updated_at)
 SELECT gen_random_uuid(),c.id,'PRIMARY',u.display_name,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM relocation_cases c JOIN users u ON u.id=c.owner_id;
ALTER TABLE checklist_items ADD COLUMN member_id uuid;
ALTER TABLE checklist_items ADD CONSTRAINT fk_checklist_member_case FOREIGN KEY(case_id,member_id) REFERENCES case_members(case_id,id) ON DELETE RESTRICT;
UPDATE checklist_items i SET member_id=m.id FROM case_members m WHERE m.case_id=i.case_id AND m.role='PRIMARY';
CREATE INDEX idx_checklist_member ON checklist_items(member_id);
ALTER TABLE checklist_items ADD COLUMN requires_apostille boolean NOT NULL DEFAULT false;
ALTER TABLE checklist_items ADD COLUMN apostille_done boolean NOT NULL DEFAULT false;
ALTER TABLE checklist_items ADD COLUMN requires_translation boolean NOT NULL DEFAULT false;
ALTER TABLE checklist_items ADD COLUMN translation_done boolean NOT NULL DEFAULT false;
ALTER TABLE checklist_items ADD COLUMN translation_hint_ru varchar(1000) NOT NULL DEFAULT '';
ALTER TABLE checklist_items ADD COLUMN translation_hint_en varchar(1000) NOT NULL DEFAULT '';
ALTER TABLE checklist_items ADD CONSTRAINT ck_apostille_applicable CHECK(NOT apostille_done OR requires_apostille);
ALTER TABLE checklist_items ADD CONSTRAINT ck_translation_applicable CHECK(NOT translation_done OR requires_translation);
UPDATE checklist_items i SET requires_apostille=c.country_code<>'AE',requires_translation=true,
 translation_hint_ru=CASE c.country_code WHEN 'AT' THEN 'Присяжный / уполномоченный переводчик (Gerichtlich beeideter Dolmetscher): уточните формат у ведомства.' WHEN 'DE' THEN 'Присяжный / уполномоченный переводчик (beglaubigte Übersetzung): уточните формат у ведомства.' WHEN 'ES' THEN 'Присяжный перевод Traducción Jurada: уточните требования UGE / консульства.' WHEN 'PT' THEN 'Заверенный перевод на португальский в форме, принимаемой консульством / AIMA.' ELSE 'Заверенный перевод; проверьте необходимость консульской легализации вместо апостиля.' END,
 translation_hint_en=CASE c.country_code WHEN 'AT' THEN 'Sworn / authorised translator (Gerichtlich beeideter Dolmetscher): confirm the accepted format.' WHEN 'DE' THEN 'Sworn / authorised translator (beglaubigte Übersetzung): confirm the accepted format.' WHEN 'ES' THEN 'Sworn translation (Traducción Jurada): confirm UGE / consular requirements.' WHEN 'PT' THEN 'Certified Portuguese translation accepted by the consulate / AIMA.' ELSE 'Certified translation; check whether consular legalisation is needed instead of an apostille.' END
 FROM relocation_cases c WHERE c.id=i.case_id AND i.document_required AND i.step_key IN ('POLICE','DEGREE','DIPLOMA');
CREATE TABLE case_shares (
 id uuid PRIMARY KEY,
 case_id uuid NOT NULL REFERENCES relocation_cases(id) ON DELETE CASCADE,
 token_hash varchar(64) NOT NULL UNIQUE CHECK(token_hash ~ '^[0-9a-f]{64}$'),
 expires_at timestamptz NOT NULL,
 revoked_at timestamptz,
 created_at timestamptz NOT NULL,
 updated_at timestamptz NOT NULL,
 version bigint NOT NULL DEFAULT 0 CHECK(version>=0)
);
CREATE INDEX idx_case_shares_case ON case_shares(case_id,created_at DESC);
CREATE INDEX idx_case_shares_expiry ON case_shares(expires_at) WHERE revoked_at IS NULL;
