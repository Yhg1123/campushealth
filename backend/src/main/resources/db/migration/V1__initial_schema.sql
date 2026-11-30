CREATE TABLE hospitals (
 id VARCHAR(48) PRIMARY KEY, name VARCHAR(120) NOT NULL, address VARCHAR(240) NOT NULL,
 phone VARCHAR(40) NOT NULL, hours VARCHAR(160) NOT NULL, enabled BOOLEAN NOT NULL DEFAULT TRUE, version INT NOT NULL DEFAULT 0
);
CREATE TABLE sys_users (
 id VARCHAR(48) PRIMARY KEY, username VARCHAR(64) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL,
 role VARCHAR(16) NOT NULL, name VARCHAR(80) NOT NULL, department VARCHAR(160) NOT NULL, phone VARCHAR(40) NOT NULL,
 hospital_id VARCHAR(48), enabled BOOLEAN NOT NULL DEFAULT TRUE, must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, version INT NOT NULL DEFAULT 0,
 FOREIGN KEY (hospital_id) REFERENCES hospitals(id), CHECK (role IN ('student','doctor','admin'))
);
CREATE TABLE student_profiles (
 user_id VARCHAR(48) PRIMARY KEY, gender VARCHAR(16) NOT NULL DEFAULT '未填写', birth VARCHAR(10) NOT NULL DEFAULT '',
 allergy VARCHAR(500) NOT NULL DEFAULT '未填写', emergency VARCHAR(160) NOT NULL DEFAULT '未填写',
 FOREIGN KEY (user_id) REFERENCES sys_users(id)
);
CREATE TABLE exam_types (
 id VARCHAR(48) PRIMARY KEY, name VARCHAR(100) NOT NULL, description VARCHAR(1000) NOT NULL,
 duration INT NOT NULL, preparation VARCHAR(1000) NOT NULL, enabled BOOLEAN NOT NULL DEFAULT TRUE, version INT NOT NULL DEFAULT 0,
 CHECK (duration BETWEEN 5 AND 300)
);
CREATE TABLE exam_schedules (
 id VARCHAR(48) PRIMARY KEY, hospital_id VARCHAR(48) NOT NULL, type_id VARCHAR(48) NOT NULL, exam_date DATE NOT NULL,
 start_time VARCHAR(5) NOT NULL, end_time VARCHAR(5) NOT NULL, capacity INT NOT NULL, reserved INT NOT NULL DEFAULT 0,
 status VARCHAR(16) NOT NULL, version INT NOT NULL DEFAULT 0,
 FOREIGN KEY (hospital_id) REFERENCES hospitals(id), FOREIGN KEY (type_id) REFERENCES exam_types(id),
 CHECK (capacity BETWEEN 1 AND 500), CHECK (reserved BETWEEN 0 AND capacity), CHECK (start_time < end_time),
 UNIQUE (hospital_id,type_id,exam_date,start_time,end_time)
);
CREATE INDEX idx_schedules_date ON exam_schedules(exam_date,status);
CREATE TABLE appointments (
 id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, schedule_id VARCHAR(48) NOT NULL,
 status VARCHAR(16) NOT NULL, reason VARCHAR(1000) NOT NULL DEFAULT '', created_at TIMESTAMP NOT NULL,
 exam_date DATE, version INT NOT NULL DEFAULT 0,
 FOREIGN KEY (student_id) REFERENCES sys_users(id), FOREIGN KEY (schedule_id) REFERENCES exam_schedules(id)
);
CREATE INDEX idx_appointments_student ON appointments(student_id,created_at);
CREATE INDEX idx_appointments_schedule ON appointments(schedule_id,status);
CREATE TABLE appointment_slots (
 student_id VARCHAR(48) NOT NULL, schedule_id VARCHAR(48) NOT NULL, appointment_id VARCHAR(48) NOT NULL UNIQUE,
 PRIMARY KEY (student_id,schedule_id), FOREIGN KEY (student_id) REFERENCES sys_users(id),
 FOREIGN KEY (schedule_id) REFERENCES exam_schedules(id), FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);
CREATE TABLE consultations (
 id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, doctor_id VARCHAR(48), subject VARCHAR(160) NOT NULL,
 description VARCHAR(4000) NOT NULL, status VARCHAR(16) NOT NULL, created_at TIMESTAMP NOT NULL, version INT NOT NULL DEFAULT 0,
 FOREIGN KEY (student_id) REFERENCES sys_users(id), FOREIGN KEY (doctor_id) REFERENCES sys_users(id)
);
CREATE INDEX idx_consultations_queue ON consultations(status,doctor_id,created_at);
CREATE INDEX idx_consultations_student ON consultations(student_id,created_at);
CREATE TABLE consultation_messages (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, consultation_id VARCHAR(48) NOT NULL, sender_id VARCHAR(48) NOT NULL,
 sender_role VARCHAR(16) NOT NULL, content VARCHAR(4000) NOT NULL, sent_at TIMESTAMP NOT NULL,
 FOREIGN KEY (consultation_id) REFERENCES consultations(id), FOREIGN KEY (sender_id) REFERENCES sys_users(id)
);
CREATE INDEX idx_messages_consultation ON consultation_messages(consultation_id,id);
CREATE TABLE clinical_notes (
 consultation_id VARCHAR(48) PRIMARY KEY, doctor_id VARCHAR(48) NOT NULL, summary VARCHAR(4000) NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY (consultation_id) REFERENCES consultations(id), FOREIGN KEY (doctor_id) REFERENCES sys_users(id)
);
CREATE TABLE exam_results (
 appointment_id VARCHAR(48) PRIMARY KEY, doctor_id VARCHAR(48) NOT NULL, measured_on DATE NOT NULL,
 height DECIMAL(6,2) NOT NULL, weight DECIMAL(6,2) NOT NULL, systolic DECIMAL(6,2) NOT NULL, diastolic DECIMAL(6,2) NOT NULL,
 summary VARCHAR(4000) NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY (appointment_id) REFERENCES appointments(id), FOREIGN KEY (doctor_id) REFERENCES sys_users(id),
 CHECK (height BETWEEN 50 AND 250), CHECK (weight BETWEEN 10 AND 300),
 CHECK (systolic BETWEEN 40 AND 260), CHECK (diastolic BETWEEN 20 AND 200), CHECK (systolic > diastolic)
);
CREATE TABLE questionnaires (
 id VARCHAR(48) PRIMARY KEY, series_code VARCHAR(48) NOT NULL, title VARCHAR(160) NOT NULL, description VARCHAR(2000) NOT NULL,
 version INT NOT NULL, status VARCHAR(16) NOT NULL, start_date DATE NOT NULL, end_date DATE NOT NULL,
 reviewer_id VARCHAR(48) NOT NULL, assessment_enabled BOOLEAN NOT NULL DEFAULT FALSE,
 FOREIGN KEY (reviewer_id) REFERENCES sys_users(id), UNIQUE (series_code,version), CHECK (start_date <= end_date)
);
CREATE TABLE questionnaire_questions (
 id VARCHAR(100) PRIMARY KEY, questionnaire_id VARCHAR(48) NOT NULL, question_code VARCHAR(48) NOT NULL,
 title VARCHAR(400) NOT NULL, kind VARCHAR(16) NOT NULL, required BOOLEAN NOT NULL, sort_order INT NOT NULL,
 FOREIGN KEY (questionnaire_id) REFERENCES questionnaires(id), UNIQUE (questionnaire_id,question_code)
);
CREATE TABLE questionnaire_options (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, question_id VARCHAR(100) NOT NULL, value VARCHAR(200) NOT NULL, sort_order INT NOT NULL,
 FOREIGN KEY (question_id) REFERENCES questionnaire_questions(id), UNIQUE (question_id,value)
);
CREATE TABLE questionnaire_submissions (
 id VARCHAR(48) PRIMARY KEY, questionnaire_id VARCHAR(48) NOT NULL, student_id VARCHAR(48) NOT NULL,
 version INT NOT NULL, reviewer_id VARCHAR(48) NOT NULL, status VARCHAR(16) NOT NULL, question_snapshot JSON NOT NULL,
 survey_snapshot JSON NOT NULL, comment VARCHAR(1000) NOT NULL DEFAULT '', submitted_at TIMESTAMP NOT NULL, reviewed_at TIMESTAMP,
 FOREIGN KEY (questionnaire_id) REFERENCES questionnaires(id), FOREIGN KEY (student_id) REFERENCES sys_users(id),
 FOREIGN KEY (reviewer_id) REFERENCES sys_users(id)
);
CREATE INDEX idx_submissions_reviewer ON questionnaire_submissions(reviewer_id,status,submitted_at);
CREATE TABLE questionnaire_answers (
 submission_id VARCHAR(48) NOT NULL, question_code VARCHAR(48) NOT NULL, answer_json JSON NOT NULL,
 PRIMARY KEY (submission_id,question_code), FOREIGN KEY (submission_id) REFERENCES questionnaire_submissions(id)
);
CREATE TABLE submission_slots (
 student_id VARCHAR(48) NOT NULL, questionnaire_id VARCHAR(48) NOT NULL, version INT NOT NULL, submission_id VARCHAR(48) NOT NULL UNIQUE,
 PRIMARY KEY (student_id,questionnaire_id,version), FOREIGN KEY (submission_id) REFERENCES questionnaire_submissions(id)
);
CREATE TABLE assessment_rules (
 id VARCHAR(48) PRIMARY KEY, series_code VARCHAR(48) NOT NULL, name VARCHAR(160) NOT NULL, type VARCHAR(40) NOT NULL,
 version INT NOT NULL, enabled BOOLEAN NOT NULL, description VARCHAR(2000) NOT NULL, scoring_method VARCHAR(60),
 UNIQUE (series_code,version)
);
CREATE TABLE health_assessments (
 id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, submission_id VARCHAR(48) NOT NULL UNIQUE,
 assessed_on DATE NOT NULL, score INT, level VARCHAR(60) NOT NULL, rule_name VARCHAR(200) NOT NULL,
 explanation VARCHAR(4000) NOT NULL, status VARCHAR(16) NOT NULL,
 rule_snapshot JSON, input_snapshot JSON NOT NULL, question_snapshot JSON NOT NULL,
 FOREIGN KEY (student_id) REFERENCES sys_users(id), FOREIGN KEY (submission_id) REFERENCES questionnaire_submissions(id),
 CHECK (score BETWEEN 0 AND 100)
);
CREATE TABLE risk_predictions (
 id VARCHAR(48) PRIMARY KEY, assessment_id VARCHAR(48) NOT NULL UNIQUE, student_id VARCHAR(48) NOT NULL,
 level VARCHAR(60) NOT NULL, advice VARCHAR(4000) NOT NULL, source_snapshot JSON NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY (assessment_id) REFERENCES health_assessments(id), FOREIGN KEY (student_id) REFERENCES sys_users(id)
);
CREATE TABLE health_records (
 id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, type VARCHAR(40) NOT NULL, title VARCHAR(200) NOT NULL,
 record_date DATE NOT NULL, source_id VARCHAR(48) NOT NULL, operator_name VARCHAR(80) NOT NULL,
 summary VARCHAR(4000) NOT NULL, values_json JSON, FOREIGN KEY (student_id) REFERENCES sys_users(id), UNIQUE (type,source_id)
);
CREATE INDEX idx_records_student ON health_records(student_id,record_date);
CREATE TABLE homepage_banners (
 id VARCHAR(48) PRIMARY KEY, title VARCHAR(160) NOT NULL, subtitle VARCHAR(300) NOT NULL, theme VARCHAR(16) NOT NULL,
 sort_order INT NOT NULL, enabled BOOLEAN NOT NULL, CHECK (sort_order BETWEEN 1 AND 20)
);
CREATE TABLE operation_logs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, actor_id VARCHAR(48), operator_name VARCHAR(80) NOT NULL, action VARCHAR(80) NOT NULL,
 target VARCHAR(100) NOT NULL, result VARCHAR(16) NOT NULL, occurred_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_logs_time ON operation_logs(occurred_at);
CREATE TABLE auth_sessions (
 token_hash CHAR(64) PRIMARY KEY, user_id VARCHAR(48) NOT NULL, csrf_token VARCHAR(64) NOT NULL,
 expires_at TIMESTAMP NOT NULL, created_at TIMESTAMP NOT NULL, FOREIGN KEY (user_id) REFERENCES sys_users(id)
);
CREATE INDEX idx_sessions_expiry ON auth_sessions(expires_at);
