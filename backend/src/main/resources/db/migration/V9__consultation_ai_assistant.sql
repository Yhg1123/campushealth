ALTER TABLE consultations ADD COLUMN ai_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE consultation_messages
 MODIFY COLUMN sender_id VARCHAR(48) NULL,
 ADD COLUMN ai_provider VARCHAR(30) NOT NULL DEFAULT '',
 ADD COLUMN ai_model VARCHAR(80) NOT NULL DEFAULT '';
CREATE TABLE doctor_presence (
 doctor_id VARCHAR(48) PRIMARY KEY, is_available BOOLEAN NOT NULL DEFAULT TRUE,
 last_seen TIMESTAMP NOT NULL, FOREIGN KEY (doctor_id) REFERENCES sys_users(id)
);
CREATE TABLE consultation_ai_runs (
 id VARCHAR(48) PRIMARY KEY, consultation_id VARCHAR(48) NOT NULL,
 source_message_id BIGINT NOT NULL UNIQUE, status VARCHAR(20) NOT NULL,
 doctor_brief TEXT, error_message VARCHAR(240) NOT NULL DEFAULT '',
 attempts INT NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
 FOREIGN KEY (consultation_id) REFERENCES consultations(id),
 FOREIGN KEY (source_message_id) REFERENCES consultation_messages(id)
);
CREATE INDEX idx_consultation_ai_queue ON consultation_ai_runs(status,updated_at);
