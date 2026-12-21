-- 预约编号使用体检开始时间。内部主键及报告、名额、问诊等关联保持不变。
ALTER TABLE appointments ADD COLUMN appointment_number VARCHAR(22) CHARACTER SET ascii;

-- 同一分钟内所有科室共用序号，含已取消记录。提交时间相同则按原主键确定顺序。
UPDATE appointments a
JOIN (
    SELECT old.id,
           CONCAT(DATE_FORMAT(s.exam_date, '%Y%m%d'), REPLACE(s.start_time, ':', '')) AS minute_key,
           ROW_NUMBER() OVER (
               PARTITION BY s.exam_date, s.start_time ORDER BY old.created_at, old.id
           ) AS seq
    FROM appointments old JOIN exam_schedules s ON s.id = old.schedule_id
) numbered ON numbered.id = a.id
SET a.appointment_number = CONCAT(numbered.minute_key, IF(numbered.seq < 10, '0', ''), numbered.seq);

ALTER TABLE appointments
    MODIFY appointment_number VARCHAR(22) CHARACTER SET ascii NOT NULL,
    ADD UNIQUE KEY uk_appointment_number (appointment_number);

CREATE TABLE appointment_number_counters (
    minute_key CHAR(12) CHARACTER SET ascii PRIMARY KEY,
    last_seq INT NOT NULL
) ENGINE=InnoDB;

INSERT INTO appointment_number_counters (minute_key, last_seq)
SELECT LEFT(appointment_number, 12), COUNT(*)
FROM appointments
GROUP BY LEFT(appointment_number, 12);
