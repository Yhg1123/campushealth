ALTER TABLE hospitals
 ADD COLUMN service_kind VARCHAR(20) NOT NULL DEFAULT 'campus',
 ADD COLUMN description VARCHAR(1000) NOT NULL DEFAULT '';
UPDATE hospitals SET service_kind='external' WHERE id='H002' AND (name LIKE '%医院%' OR address LIKE '%校外%');
INSERT INTO hospitals (id,name,address,phone,hours,service_kind,description) VALUES
 ('CD_EXAM','健康体检科','校医院，具体报到地点以排班说明为准','未登记','以开放排班为准','campus','常规体检、项目安排与检查结果说明。'),
 ('CD_COUNSEL','健康咨询科','校医院，具体报到地点以服务说明为准','未登记','以开放排班为准','campus','日常健康问题、生活习惯与校园健康服务咨询。'),
 ('CD_SPORT','运动健康科','校医院，具体报到地点以服务说明为准','未登记','以开放排班为准','campus','运动健康服务咨询与检查安排。');
ALTER TABLE sys_users
 ADD COLUMN registration_status VARCHAR(16) NOT NULL DEFAULT 'approved',
 ADD COLUMN registration_note VARCHAR(500) NOT NULL DEFAULT '',
 ADD COLUMN registration_requested_at TIMESTAMP NULL,
 ADD COLUMN registration_reviewed_at TIMESTAMP NULL;
ALTER TABLE appointments ADD COLUMN is_simulated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE consultations ADD COLUMN is_simulated BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE referrals (
 id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, doctor_id VARCHAR(48) NOT NULL,
 source_type VARCHAR(20) NOT NULL, source_id VARCHAR(48) NOT NULL, hospital_id VARCHAR(48) NOT NULL,
 reason VARCHAR(1500) NOT NULL, instructions VARCHAR(1500) NOT NULL, hospital_snapshot JSON NOT NULL,
 created_at TIMESTAMP NOT NULL, is_simulated BOOLEAN NOT NULL DEFAULT FALSE,
 FOREIGN KEY (student_id) REFERENCES sys_users(id), FOREIGN KEY (doctor_id) REFERENCES sys_users(id),
 FOREIGN KEY (hospital_id) REFERENCES hospitals(id)
);
CREATE INDEX idx_referrals_student ON referrals(student_id,created_at);
