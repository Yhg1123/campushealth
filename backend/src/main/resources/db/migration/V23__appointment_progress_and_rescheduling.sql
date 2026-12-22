ALTER TABLE appointments
    ADD COLUMN confirmed_at TIMESTAMP NULL,
    ADD COLUMN closed_at TIMESTAMP NULL,
    ADD COLUMN previous_appointment_id VARCHAR(48) NULL,
    ADD UNIQUE KEY uq_appointment_successor (previous_appointment_id),
    ADD CONSTRAINT fk_previous_appointment FOREIGN KEY (previous_appointment_id) REFERENCES appointments(id);

CREATE INDEX idx_doctor_day_time ON exam_schedules (doctor_id, exam_date, start_time, end_time);

-- 仅旧版明确记录为已确认且未报到的超时预约可归类为未到检。缺失的操作时间保留为空。
UPDATE appointments
SET status='未到检', reason='预约已确认，时段结束时没有报到或现场核验记录。', version=version+1
WHERE status='已过期' AND reason='时段结束前未核验到场'
  AND is_simulated=FALSE AND arrived_at IS NULL AND checked_in_at IS NULL;
