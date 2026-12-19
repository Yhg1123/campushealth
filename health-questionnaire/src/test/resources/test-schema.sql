CREATE TABLE IF NOT EXISTS questionnaire (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    status TINYINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    questionnaire_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    title VARCHAR(500) NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_question_questionnaire FOREIGN KEY (questionnaire_id)
        REFERENCES questionnaire (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS question_option (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT NOT NULL,
    content VARCHAR(500) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_option_question FOREIGN KEY (question_id)
        REFERENCES question (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS answer_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    questionnaire_id BIGINT NOT NULL,
    respondent VARCHAR(100),
    submitted_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_record_questionnaire FOREIGN KEY (questionnaire_id)
        REFERENCES questionnaire (id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS answer_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    record_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    option_id BIGINT,
    text_answer VARCHAR(1000),
    CONSTRAINT fk_item_record FOREIGN KEY (record_id)
        REFERENCES answer_record (id) ON DELETE CASCADE,
    CONSTRAINT fk_item_question FOREIGN KEY (question_id)
        REFERENCES question (id) ON DELETE RESTRICT,
    CONSTRAINT fk_item_option FOREIGN KEY (option_id)
        REFERENCES question_option (id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS questionnaire_cover (
    questionnaire_id BIGINT NOT NULL PRIMARY KEY,
    object_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    uploaded_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_cover_questionnaire FOREIGN KEY (questionnaire_id)
        REFERENCES questionnaire (id) ON DELETE CASCADE
);
