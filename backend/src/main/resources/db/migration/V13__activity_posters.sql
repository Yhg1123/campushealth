CREATE TABLE poster_images (
 id VARCHAR(48) PRIMARY KEY,
 file_name VARCHAR(80) NOT NULL UNIQUE,
 original_name VARCHAR(160) NOT NULL,
 content_type VARCHAR(40) NOT NULL,
 byte_size INT NOT NULL,
 width INT NOT NULL,
 height INT NOT NULL,
 created_by VARCHAR(48) NOT NULL,
 created_at TIMESTAMP NOT NULL,
 FOREIGN KEY (created_by) REFERENCES sys_users(id)
);

ALTER TABLE homepage_banners
 ADD COLUMN version INT NOT NULL DEFAULT 1,
 ADD COLUMN kind VARCHAR(16) NOT NULL DEFAULT 'booking',
 ADD COLUMN image_id VARCHAR(48) NULL,
 ADD COLUMN presentation VARCHAR(16) NOT NULL DEFAULT 'cover',
 ADD COLUMN content TEXT NULL,
 ADD COLUMN button_text VARCHAR(30) NOT NULL DEFAULT '',
 ADD COLUMN starts_on DATE NULL,
 ADD COLUMN ends_on DATE NULL,
 ADD COLUMN hospital_id VARCHAR(48) NULL,
 ADD COLUMN type_id VARCHAR(48) NULL,
 ADD COLUMN schedule_id VARCHAR(48) NULL,
 ADD COLUMN questionnaire_id VARCHAR(48) NULL,
 ADD COLUMN hide_completed BOOLEAN NOT NULL DEFAULT TRUE,
 ADD FOREIGN KEY (image_id) REFERENCES poster_images(id),
 ADD FOREIGN KEY (hospital_id) REFERENCES hospitals(id),
 ADD FOREIGN KEY (type_id) REFERENCES exam_types(id),
 ADD FOREIGN KEY (schedule_id) REFERENCES exam_schedules(id),
 ADD FOREIGN KEY (questionnaire_id) REFERENCES questionnaires(id);
