CREATE TABLE doctor_attendance (
 id VARCHAR(48) PRIMARY KEY,
 sequence_no BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 doctor_id VARCHAR(48) NOT NULL,
 hospital_id VARCHAR(48) NOT NULL,
 checked_in_at TIMESTAMP NOT NULL,
 expected_end_at TIMESTAMP NOT NULL,
 checked_out_at TIMESTAMP NULL,
 end_reason VARCHAR(20) NOT NULL DEFAULT '',
 location VARCHAR(240) NOT NULL,
 service_note VARCHAR(300) NOT NULL DEFAULT '',
 version INT NOT NULL DEFAULT 0,
 FOREIGN KEY (doctor_id) REFERENCES sys_users(id),
 FOREIGN KEY (hospital_id) REFERENCES hospitals(id),
 INDEX idx_attendance_doctor_time (doctor_id,checked_in_at),
 INDEX idx_attendance_open (checked_out_at,expected_end_at)
);
