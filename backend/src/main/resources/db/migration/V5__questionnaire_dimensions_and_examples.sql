ALTER TABLE questionnaires ADD COLUMN assessment_method VARCHAR(40) NOT NULL DEFAULT 'legacy';
ALTER TABLE questionnaire_questions ADD COLUMN scoring_json JSON NULL;
ALTER TABLE questionnaire_submissions ADD COLUMN is_simulated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE health_assessments ADD COLUMN dimensions_json JSON NULL;
CREATE TABLE data_packages (
 package_key VARCHAR(80) PRIMARY KEY,
 installed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 description VARCHAR(500) NOT NULL
);
