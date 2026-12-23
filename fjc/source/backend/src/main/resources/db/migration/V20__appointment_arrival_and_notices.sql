ALTER TABLE appointments
  ADD COLUMN arrived_at TIMESTAMP NULL,
  ADD COLUMN arrived_by VARCHAR(48) NULL,
  ADD COLUMN student_notice_at TIMESTAMP NULL,
  ADD COLUMN doctor_notice_at TIMESTAMP NULL,
  ADD CONSTRAINT fk_appointment_arrival_doctor FOREIGN KEY (arrived_by) REFERENCES sys_users(id),
  ADD INDEX idx_appointment_expiry (status, is_simulated, arrived_at, schedule_id),
  ADD INDEX idx_appointment_student_slot (student_id, schedule_id, status);

UPDATE appointments a JOIN exam_schedules s ON s.id=a.schedule_id
SET a.doctor_notice_at=a.created_at
WHERE a.status='待确认' AND a.is_simulated=FALSE AND s.doctor_id IS NOT NULL;
