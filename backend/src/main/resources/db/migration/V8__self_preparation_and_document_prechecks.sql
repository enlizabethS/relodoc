-- Expert statuses and all existing data remain unchanged.
ALTER TABLE documents ADD COLUMN pre_check jsonb;
ALTER TABLE documents ADD CONSTRAINT ck_pre_check_object CHECK(pre_check IS NULL OR jsonb_typeof(pre_check)='object');
