ALTER TABLE exam_types ADD COLUMN service_flow VARCHAR(2000) NOT NULL DEFAULT '提交预约并等待确认\n按预约时间到报到地点核验身份\n按照现场指引完成检查\n医生审核归档后，在健康档案查看结果';
ALTER TABLE exam_schedules
 ADD COLUMN doctor_id VARCHAR(48) NULL,
 ADD COLUMN checkin_location VARCHAR(240) NOT NULL DEFAULT '',
 ADD COLUMN notes VARCHAR(1000) NOT NULL DEFAULT '',
 ADD CONSTRAINT fk_schedule_doctor FOREIGN KEY (doctor_id) REFERENCES sys_users(id);
CREATE INDEX idx_schedule_doctor ON exam_schedules(doctor_id,exam_date);
ALTER TABLE appointments ADD COLUMN guide_snapshot JSON NULL;
