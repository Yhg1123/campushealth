-- Cover the consultation part of the doctor's student access query.
CREATE INDEX idx_consultations_doctor_scope
    ON consultations (doctor_id, is_simulated, student_id);
