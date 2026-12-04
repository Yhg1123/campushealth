-- These two fixed IDs come exclusively from the original course seed file.
-- User-created submissions use generated IDs and are not changed.
UPDATE questionnaire_submissions
 SET is_simulated=TRUE, survey_snapshot=JSON_SET(survey_snapshot,'$.isSimulated',TRUE)
 WHERE id IN ('TJ20261129001','TJ20261110001');
DELETE FROM submission_slots WHERE submission_id IN ('TJ20261129001','TJ20261110001');
