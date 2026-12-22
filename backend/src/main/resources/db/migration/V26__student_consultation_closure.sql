-- 【后端】【问诊复核】学生结束仅关闭对话，复核人不自动获得接诊医生的档案权限。
ALTER TABLE consultations
    ADD COLUMN student_ended_at TIMESTAMP NULL,
    ADD COLUMN closure_reviewer_id VARCHAR(48) NULL,
    ADD COLUMN closure_reviewed_at TIMESTAMP NULL,
    ADD COLUMN closure_decision VARCHAR(16) NULL,
    ADD COLUMN closure_note VARCHAR(500) NULL,
    ADD CONSTRAINT fk_consultation_closure_reviewer FOREIGN KEY (closure_reviewer_id) REFERENCES sys_users(id),
    ADD INDEX idx_consultation_review (closure_reviewer_id, status, doctor_id, student_ended_at);
