-- 既往版本不补造审核依据。新版本写入适用范围、依据、复核步骤与变更说明。
ALTER TABLE assessment_rules
 ADD COLUMN applies_to VARCHAR(300) NOT NULL DEFAULT '',
 ADD COLUMN source_note VARCHAR(500) NOT NULL DEFAULT '',
 ADD COLUMN review_steps VARCHAR(1000) NOT NULL DEFAULT '',
 ADD COLUMN revision_note VARCHAR(300) NOT NULL DEFAULT '';
