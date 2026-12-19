-- 健康问卷模块建表脚本（MySQL 8）
-- 应用启动时会自动执行本脚本；脚本可重复执行（IF NOT EXISTS）。

CREATE TABLE IF NOT EXISTS questionnaire (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL COMMENT '问卷标题',
    description VARCHAR(2000) NULL COMMENT '问卷描述',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布 2已关闭',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    updated_at DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_questionnaire_status (status),
    KEY idx_questionnaire_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='问卷';

CREATE TABLE IF NOT EXISTS question (
    id BIGINT NOT NULL AUTO_INCREMENT,
    questionnaire_id BIGINT NOT NULL COMMENT '所属问卷',
    type VARCHAR(20) NOT NULL COMMENT 'SINGLE/MULTIPLE/TEXT/RATING',
    title VARCHAR(500) NOT NULL COMMENT '题干',
    is_required TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否必答',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '题目排序',
    PRIMARY KEY (id),
    KEY idx_question_questionnaire (questionnaire_id, sort_order),
    CONSTRAINT fk_question_questionnaire FOREIGN KEY (questionnaire_id)
        REFERENCES questionnaire (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='题目';

CREATE TABLE IF NOT EXISTS question_option (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL COMMENT '所属题目',
    content VARCHAR(500) NOT NULL COMMENT '选项内容',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '选项排序',
    PRIMARY KEY (id),
    KEY idx_option_question (question_id, sort_order),
    CONSTRAINT fk_option_question FOREIGN KEY (question_id)
        REFERENCES question (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='选项';

CREATE TABLE IF NOT EXISTS answer_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    questionnaire_id BIGINT NOT NULL COMMENT '所属问卷',
    respondent VARCHAR(100) NULL COMMENT '作答人标识，可为空',
    submitted_at DATETIME NOT NULL COMMENT '提交时间',
    PRIMARY KEY (id),
    KEY idx_record_questionnaire (questionnaire_id, submitted_at),
    CONSTRAINT fk_record_questionnaire FOREIGN KEY (questionnaire_id)
        REFERENCES questionnaire (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='一次作答记录';

CREATE TABLE IF NOT EXISTS answer_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    record_id BIGINT NOT NULL COMMENT '所属作答记录',
    question_id BIGINT NOT NULL COMMENT '题目',
    option_id BIGINT NULL COMMENT '所选选项（选择题）',
    text_answer VARCHAR(1000) NULL COMMENT '文本答案（简答题、评分题）',
    PRIMARY KEY (id),
    KEY idx_item_record (record_id),
    KEY idx_item_question (question_id),
    KEY idx_item_option (option_id),
    CONSTRAINT fk_item_record FOREIGN KEY (record_id)
        REFERENCES answer_record (id) ON DELETE CASCADE,
    CONSTRAINT fk_item_question FOREIGN KEY (question_id)
        REFERENCES question (id) ON DELETE RESTRICT,
    CONSTRAINT fk_item_option FOREIGN KEY (option_id)
        REFERENCES question_option (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答案明细';

-- 作业二：问卷封面（MinIO 对象 key），每份问卷最多一张
CREATE TABLE IF NOT EXISTS questionnaire_cover (
    questionnaire_id BIGINT NOT NULL,
    object_name VARCHAR(255) NOT NULL COMMENT 'MinIO 对象 key',
    content_type VARCHAR(100) NOT NULL COMMENT '图片 Content-Type',
    file_size BIGINT NOT NULL COMMENT '文件字节数',
    uploaded_at DATETIME NOT NULL COMMENT '上传时间',
    PRIMARY KEY (questionnaire_id),
    CONSTRAINT fk_cover_questionnaire FOREIGN KEY (questionnaire_id)
        REFERENCES questionnaire (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='问卷封面';
