-- 功能模块 · 病情预测（教学风险提示）。不把历史演示数据批量转成学生预警。
ALTER TABLE student_profiles ADD COLUMN share_risk_history BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE risk_reviews (
 id VARCHAR(48) PRIMARY KEY,
 student_id VARCHAR(48) NOT NULL,
 doctor_id VARCHAR(48) NOT NULL,
 assessment_id VARCHAR(48),
 appointment_id VARCHAR(48),
 trigger_name VARCHAR(32) NOT NULL,
 rule_id VARCHAR(48) NOT NULL,
 rule_snapshot JSON NOT NULL,
 evidence_json JSON NOT NULL,
 fingerprint CHAR(64) NOT NULL,
 alert_count INT NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT '待复核',
 due_on DATE,
 created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 version INT NOT NULL DEFAULT 0,
 UNIQUE (student_id, fingerprint),
 INDEX idx_review_doctor(doctor_id, status, due_on),
 FOREIGN KEY (student_id) REFERENCES sys_users(id),
 FOREIGN KEY (doctor_id) REFERENCES sys_users(id),
 FOREIGN KEY (assessment_id) REFERENCES health_assessments(id),
 FOREIGN KEY (appointment_id) REFERENCES exam_results(appointment_id),
 FOREIGN KEY (rule_id) REFERENCES assessment_rules(id),
 CHECK (assessment_id IS NOT NULL OR appointment_id IS NOT NULL),
 CHECK ((status IN ('待复核','已完成') AND due_on IS NULL) OR (status IN ('待随访','已反馈') AND due_on IS NOT NULL))
);

CREATE TABLE risk_review_events (
 review_id VARCHAR(48) NOT NULL,
 version INT NOT NULL,
 actor_id VARCHAR(48) NOT NULL,
 actor_name VARCHAR(80) NOT NULL,
 action VARCHAR(20) NOT NULL,
 note VARCHAR(1000) NOT NULL,
 due_on DATE,
 created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (review_id, version),
 FOREIGN KEY (review_id) REFERENCES risk_reviews(id),
 FOREIGN KEY (actor_id) REFERENCES sys_users(id)
);
