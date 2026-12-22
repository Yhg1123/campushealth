-- 空组名保留原有个人排班。同科室、同项目、同一时段可由不同体检组并行接诊。
ALTER TABLE exam_schedules
    ADD COLUMN team_name VARCHAR(60) NOT NULL DEFAULT '',
    ADD UNIQUE KEY uq_exam_slot_team (hospital_id,type_id,exam_date,start_time,end_time,team_name);
ALTER TABLE exam_schedules DROP INDEX hospital_id;

CREATE TABLE exam_schedule_members (
    schedule_id VARCHAR(48) NOT NULL,
    doctor_id VARCHAR(48) NOT NULL,
    items_json JSON NOT NULL,
    PRIMARY KEY (schedule_id,doctor_id),
    FOREIGN KEY (schedule_id) REFERENCES exam_schedules(id),
    FOREIGN KEY (doctor_id) REFERENCES sys_users(id)
);

-- 每位医生只写自己的登记。提交后锁定，组长汇总归档时签名及分工随报告保留。
ALTER TABLE exam_result_drafts
    DROP PRIMARY KEY, ADD PRIMARY KEY (appointment_id,doctor_id),
    ADD COLUMN submitted_at TIMESTAMP NULL,
    ADD COLUMN signer VARCHAR(160) NULL;
