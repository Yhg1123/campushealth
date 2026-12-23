-- 专项体检不补造身高、体重和血压。保留既有数值约束与旧报告。
ALTER TABLE exam_results
    MODIFY height DECIMAL(6,2) NULL,
    MODIFY weight DECIMAL(6,2) NULL,
    MODIFY systolic DECIMAL(6,2) NULL,
    MODIFY diastolic DECIMAL(6,2) NULL,
    ADD COLUMN findings_json JSON NULL;

CREATE TABLE exam_result_drafts (
    appointment_id VARCHAR(48) PRIMARY KEY,
    doctor_id VARCHAR(48) NOT NULL,
    revision INT NOT NULL,
    data_json JSON NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (appointment_id) REFERENCES appointments(id),
    FOREIGN KEY (doctor_id) REFERENCES sys_users(id)
);
