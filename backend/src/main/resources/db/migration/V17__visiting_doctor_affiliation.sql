-- 外聘来源不改变医生的校内接诊科室和预约权限。
ALTER TABLE sys_users
 ADD COLUMN external_hospital_id VARCHAR(48) NULL,
 ADD CONSTRAINT fk_doctor_external_hospital FOREIGN KEY (external_hospital_id) REFERENCES hospitals(id),
 ADD CONSTRAINT ck_doctor_external_hospital CHECK (external_hospital_id IS NULL OR (role='doctor' AND hospital_id IS NOT NULL AND external_hospital_id<>hospital_id));
