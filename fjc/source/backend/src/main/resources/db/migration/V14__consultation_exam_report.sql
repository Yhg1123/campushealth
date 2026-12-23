-- 仅学生主动从已归档报告发起问诊时建立关联。日常问诊及历史问诊保留空值。
ALTER TABLE consultations
    ADD COLUMN exam_appointment_id VARCHAR(48) NULL,
    ADD INDEX idx_consultation_report_status (exam_appointment_id, status),
    ADD CONSTRAINT fk_consultation_report FOREIGN KEY (exam_appointment_id)
        REFERENCES exam_results (appointment_id);
