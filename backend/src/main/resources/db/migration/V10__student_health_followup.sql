ALTER TABLE student_profiles
 ADD COLUMN medical_history VARCHAR(2000) NOT NULL DEFAULT '',
 ADD COLUMN current_concern VARCHAR(1000) NOT NULL DEFAULT '';

CREATE TABLE health_followups (
 id VARCHAR(48) PRIMARY KEY,
 student_id VARCHAR(48) NOT NULL,
 trend VARCHAR(16) NOT NULL,
 note VARCHAR(1000) NOT NULL,
 created_at TIMESTAMP NOT NULL,
 FOREIGN KEY (student_id) REFERENCES sys_users(id),
 CHECK (trend IN ('好转','差不多','加重'))
);
CREATE INDEX idx_health_followups_student ON health_followups(student_id,created_at);
