CREATE TABLE login_banners (
    id VARCHAR(48) PRIMARY KEY,
    label VARCHAR(18) NOT NULL DEFAULT '',
    title VARCHAR(12) NOT NULL,
    second_line VARCHAR(12) NOT NULL DEFAULT '',
    subtitle VARCHAR(70) NOT NULL DEFAULT '',
    theme VARCHAR(16) NOT NULL,
    image_id VARCHAR(48) NULL,
    sort_order INT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    starts_on DATE NULL,
    ends_on DATE NULL,
    version INT NOT NULL DEFAULT 1,
    FOREIGN KEY (image_id) REFERENCES poster_images(id),
    INDEX idx_login_banner_order (sort_order, id)
);

INSERT INTO login_banners (id, label, title, second_line, subtitle, theme, sort_order) VALUES
('LOGIN_01', '校园健康服务', '让健康，', '成为校园日常。', '从一次体检、一段沟通开始，照顾好每一天的自己。', 'running', 1),
('LOGIN_02', '在线预约体检', '体检有安排，', '健康有回音。', '选择合适的时间，在线预约，让校园健康服务触手可及。', 'teal', 2),
('LOGIN_03', '记录健康变化', '每一次记录，', '都为更好的你。', '连接健康问诊、个人档案与问卷评估，陪伴你的校园时光。', 'blue', 3);
