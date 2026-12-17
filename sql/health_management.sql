-- =============================================================
-- 基于 Spring Boot + Vue 的高校学生健康管理系统
-- 数据库初始化脚本（MySQL 8.0+）
-- 执行方式：mysql -uroot -p < health_management.sql
-- 默认账号：admin / doctor01 / 2021001，初始密码均为 123456
-- =============================================================

DROP DATABASE IF EXISTS health_management;
CREATE DATABASE health_management DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE health_management;

-- -------------------------------------------------------------
-- 1. 管理员表
-- -------------------------------------------------------------
CREATE TABLE sys_admin (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
    name        VARCHAR(50)  NOT NULL COMMENT '姓名',
    avatar      VARCHAR(255) DEFAULT NULL COMMENT '头像',
    phone       VARCHAR(20)  DEFAULT NULL COMMENT '联系电话',
    email       VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    status      TINYINT      DEFAULT 1 COMMENT '1 启用 0 禁用',
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL,
    UNIQUE KEY uk_admin_username (username)
) ENGINE = InnoDB COMMENT '管理员';

-- -------------------------------------------------------------
-- 2. 高校学生表
-- -------------------------------------------------------------
CREATE TABLE student (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
    student_no  VARCHAR(30)  NOT NULL COMMENT '学号',
    name        VARCHAR(50)  NOT NULL COMMENT '姓名',
    gender      VARCHAR(4)   DEFAULT '男' COMMENT '性别',
    birthday    DATE         DEFAULT NULL COMMENT '出生日期',
    phone       VARCHAR(20)  DEFAULT NULL,
    email       VARCHAR(100) DEFAULT NULL,
    college     VARCHAR(50)  DEFAULT NULL COMMENT '学院',
    major       VARCHAR(50)  DEFAULT NULL COMMENT '专业',
    class_name  VARCHAR(50)  DEFAULT NULL COMMENT '班级',
    avatar      VARCHAR(255) DEFAULT NULL,
    height      DOUBLE       DEFAULT NULL COMMENT '身高 cm',
    weight      DOUBLE       DEFAULT NULL COMMENT '体重 kg',
    blood_type  VARCHAR(10)  DEFAULT NULL COMMENT '血型',
    status      TINYINT      DEFAULT 1 COMMENT '1 在读 0 离校',
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL,
    UNIQUE KEY uk_student_username (username),
    UNIQUE KEY uk_student_no (student_no),
    KEY idx_student_college (college)
) ENGINE = InnoDB COMMENT '高校学生';

-- -------------------------------------------------------------
-- 3. 医生表
-- -------------------------------------------------------------
CREATE TABLE doctor (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    username     VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password     VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
    name         VARCHAR(50)  NOT NULL,
    gender       VARCHAR(4)   DEFAULT '男',
    title        VARCHAR(30)  DEFAULT NULL COMMENT '职称',
    department   VARCHAR(50)  DEFAULT NULL COMMENT '科室',
    hospital_id  BIGINT       DEFAULT NULL COMMENT '所属医院',
    phone        VARCHAR(20)  DEFAULT NULL,
    email        VARCHAR(100) DEFAULT NULL,
    avatar       VARCHAR(255) DEFAULT NULL,
    introduction VARCHAR(500) DEFAULT NULL COMMENT '擅长领域',
    status       TINYINT      DEFAULT 1 COMMENT '1 在职 0 停诊',
    create_time  DATETIME     DEFAULT NULL,
    update_time  DATETIME     DEFAULT NULL,
    UNIQUE KEY uk_doctor_username (username)
) ENGINE = InnoDB COMMENT '医生';

-- -------------------------------------------------------------
-- 4. 轮播图表
-- -------------------------------------------------------------
CREATE TABLE banner (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    title       VARCHAR(100) NOT NULL,
    image_url   VARCHAR(255) NOT NULL,
    link_url    VARCHAR(255) DEFAULT NULL,
    sort        INT          DEFAULT 0 COMMENT '排序，越小越前',
    status      TINYINT      DEFAULT 1 COMMENT '1 显示 0 隐藏',
    remark      VARCHAR(255) DEFAULT NULL,
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL
) ENGINE = InnoDB COMMENT '首页轮播图';

-- -------------------------------------------------------------
-- 5. 医院信息表
-- -------------------------------------------------------------
CREATE TABLE hospital (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    address     VARCHAR(255) DEFAULT NULL,
    phone       VARCHAR(30)  DEFAULT NULL,
    level       VARCHAR(30)  DEFAULT NULL COMMENT '等级',
    time_slots  VARCHAR(255) DEFAULT NULL COMMENT '可预约时段，逗号分隔',
    description VARCHAR(500) DEFAULT NULL,
    image_url   VARCHAR(255) DEFAULT NULL,
    status      TINYINT      DEFAULT 1 COMMENT '1 可预约 0 停用',
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL
) ENGINE = InnoDB COMMENT '医院信息';

-- -------------------------------------------------------------
-- 6. 体检类型表
-- -------------------------------------------------------------
CREATE TABLE checkup_type (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    name           VARCHAR(100)   NOT NULL,
    price          DECIMAL(10, 2) DEFAULT 0.00,
    items          VARCHAR(500)   DEFAULT NULL COMMENT '检查项目，逗号分隔',
    description    VARCHAR(500)   DEFAULT NULL,
    suitable_crowd VARCHAR(255)   DEFAULT NULL COMMENT '建议人群',
    status         TINYINT        DEFAULT 1 COMMENT '1 上架 0 下架',
    create_time    DATETIME       DEFAULT NULL,
    update_time    DATETIME       DEFAULT NULL
) ENGINE = InnoDB COMMENT '体检类型';

-- -------------------------------------------------------------
-- 7. 体检预约表
-- -------------------------------------------------------------
CREATE TABLE checkup_appointment (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id       BIGINT       NOT NULL,
    checkup_type_id  BIGINT       NOT NULL,
    hospital_id      BIGINT       DEFAULT NULL,
    appointment_date DATE         NOT NULL COMMENT '预约日期',
    time_slot        VARCHAR(30)  DEFAULT NULL COMMENT '预约时段',
    status           TINYINT      DEFAULT 0 COMMENT '0 待审核 1 已通过 2 已驳回 3 已完成 4 已取消',
    remark           VARCHAR(255) DEFAULT NULL COMMENT '学生备注',
    audit_remark     VARCHAR(255) DEFAULT NULL COMMENT '审核意见',
    doctor_id        BIGINT       DEFAULT NULL COMMENT '审核医生',
    create_time      DATETIME     DEFAULT NULL,
    update_time      DATETIME     DEFAULT NULL,
    KEY idx_appointment_student (student_id),
    KEY idx_appointment_date (appointment_date)
) ENGINE = InnoDB COMMENT '体检预约';

-- -------------------------------------------------------------
-- 8. 健康档案表
-- -------------------------------------------------------------
CREATE TABLE health_record (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id      BIGINT       NOT NULL,
    height          DOUBLE       DEFAULT NULL COMMENT '身高 cm',
    weight          DOUBLE       DEFAULT NULL COMMENT '体重 kg',
    bmi             DOUBLE       DEFAULT NULL COMMENT '体质指数',
    blood_pressure  VARCHAR(20)  DEFAULT NULL COMMENT '血压',
    heart_rate      INT          DEFAULT NULL COMMENT '心率',
    blood_sugar     DOUBLE       DEFAULT NULL COMMENT '血糖 mmol/L',
    vision_left     DOUBLE       DEFAULT NULL COMMENT '左眼视力',
    vision_right    DOUBLE       DEFAULT NULL COMMENT '右眼视力',
    allergy         VARCHAR(255) DEFAULT NULL COMMENT '过敏史',
    medical_history VARCHAR(500) DEFAULT NULL COMMENT '既往病史',
    checkup_date    DATE         DEFAULT NULL COMMENT '体检日期',
    hospital_id     BIGINT       DEFAULT NULL,
    doctor_id       BIGINT       DEFAULT NULL,
    remark          VARCHAR(255) DEFAULT NULL,
    create_time     DATETIME     DEFAULT NULL,
    update_time     DATETIME     DEFAULT NULL,
    KEY idx_record_student (student_id)
) ENGINE = InnoDB COMMENT '健康档案';

-- -------------------------------------------------------------
-- 9. 健康评级表
-- -------------------------------------------------------------
CREATE TABLE health_rating (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id  BIGINT       NOT NULL,
    record_id   BIGINT       DEFAULT NULL COMMENT '关联体检记录',
    level       VARCHAR(4)   DEFAULT NULL COMMENT 'A/B/C/D',
    score       INT          DEFAULT NULL COMMENT '综合得分',
    suggestion  VARCHAR(1000) DEFAULT NULL COMMENT '健康建议',
    doctor_id   BIGINT       DEFAULT NULL,
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL,
    KEY idx_rating_student (student_id)
) ENGINE = InnoDB COMMENT '健康评级';

-- -------------------------------------------------------------
-- 10. 健康问诊表
-- -------------------------------------------------------------
CREATE TABLE consultation (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id  BIGINT       NOT NULL,
    doctor_id   BIGINT       DEFAULT NULL,
    title       VARCHAR(100) NOT NULL,
    content     VARCHAR(1000) NOT NULL COMMENT '症状描述',
    images      VARCHAR(1000) DEFAULT NULL COMMENT '图片，逗号分隔',
    status      TINYINT      DEFAULT 0 COMMENT '0 待接诊 1 问诊中 2 已完成 3 已取消',
    diagnosis   VARCHAR(1000) DEFAULT NULL COMMENT '诊断结论',
    severity    VARCHAR(10)  DEFAULT '普通' COMMENT '普通/较重/紧急',
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL,
    KEY idx_consultation_student (student_id),
    KEY idx_consultation_doctor (doctor_id)
) ENGINE = InnoDB COMMENT '健康问诊';

-- -------------------------------------------------------------
-- 11. 问诊消息表（病历问诊记录）
-- -------------------------------------------------------------
CREATE TABLE consultation_message (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    consultation_id BIGINT        NOT NULL,
    sender_type     VARCHAR(10)   NOT NULL COMMENT 'STUDENT/DOCTOR',
    sender_id       BIGINT        DEFAULT NULL,
    sender_name     VARCHAR(50)   DEFAULT NULL,
    content         VARCHAR(2000) NOT NULL,
    diagnosis_flag  TINYINT       DEFAULT 0 COMMENT '1 为诊断结论',
    create_time     DATETIME      DEFAULT NULL,
    update_time     DATETIME      DEFAULT NULL,
    KEY idx_message_consultation (consultation_id)
) ENGINE = InnoDB COMMENT '问诊消息';

-- -------------------------------------------------------------
-- 12. 病情预测表
-- -------------------------------------------------------------
CREATE TABLE disease_prediction (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id   BIGINT       NOT NULL,
    symptoms     VARCHAR(1000) NOT NULL COMMENT '症状描述',
    disease_name VARCHAR(100) DEFAULT NULL COMMENT '预测病种',
    probability  DOUBLE       DEFAULT NULL COMMENT '匹配概率',
    risk_level   VARCHAR(10)  DEFAULT '低' COMMENT '低/中/高',
    suggestion   VARCHAR(1000) DEFAULT NULL,
    department   VARCHAR(50)  DEFAULT NULL COMMENT '建议科室',
    doctor_id    BIGINT       DEFAULT NULL,
    create_time  DATETIME     DEFAULT NULL,
    update_time  DATETIME     DEFAULT NULL,
    KEY idx_prediction_student (student_id)
) ENGINE = InnoDB COMMENT '病情预测';

-- -------------------------------------------------------------
-- 13. 问卷调查表
-- -------------------------------------------------------------
CREATE TABLE questionnaire (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    title       VARCHAR(150)  NOT NULL,
    description VARCHAR(500)  DEFAULT NULL,
    start_time  DATETIME      DEFAULT NULL,
    end_time    DATETIME      DEFAULT NULL,
    status      TINYINT       DEFAULT 1 COMMENT '1 已发布 0 草稿/已关闭',
    need_audit  TINYINT       DEFAULT 1 COMMENT '1 需医生审核',
    create_time DATETIME      DEFAULT NULL,
    update_time DATETIME      DEFAULT NULL
) ENGINE = InnoDB COMMENT '问卷调查';

-- -------------------------------------------------------------
-- 14. 问卷题目表
-- -------------------------------------------------------------
CREATE TABLE survey_question (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    questionnaire_id BIGINT       NOT NULL,
    title            VARCHAR(255) NOT NULL,
    type             TINYINT      DEFAULT 1 COMMENT '1 单选 2 多选 3 简答',
    sort             INT          DEFAULT 0,
    required         TINYINT      DEFAULT 1 COMMENT '1 必答',
    create_time      DATETIME     DEFAULT NULL,
    update_time      DATETIME     DEFAULT NULL,
    KEY idx_question_questionnaire (questionnaire_id)
) ENGINE = InnoDB COMMENT '问卷题目';

-- -------------------------------------------------------------
-- 15. 问卷选项表
-- -------------------------------------------------------------
CREATE TABLE survey_option (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    question_id BIGINT       NOT NULL,
    content     VARCHAR(255) NOT NULL,
    sort        INT          DEFAULT 0,
    create_time DATETIME     DEFAULT NULL,
    update_time DATETIME     DEFAULT NULL,
    KEY idx_option_question (question_id)
) ENGINE = InnoDB COMMENT '问卷选项';

-- -------------------------------------------------------------
-- 16. 问卷回答表
-- -------------------------------------------------------------
CREATE TABLE survey_answer (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    questionnaire_id BIGINT       NOT NULL,
    student_id       BIGINT       NOT NULL,
    answer_json      TEXT         COMMENT '回答 JSON',
    status           TINYINT      DEFAULT 0 COMMENT '0 待审核 1 通过 2 驳回',
    audit_remark     VARCHAR(500) DEFAULT NULL COMMENT '医生点评',
    doctor_id        BIGINT       DEFAULT NULL,
    audit_time       DATETIME     DEFAULT NULL,
    create_time      DATETIME     DEFAULT NULL,
    update_time      DATETIME     DEFAULT NULL,
    KEY idx_answer_questionnaire (questionnaire_id),
    KEY idx_answer_student (student_id)
) ENGINE = InnoDB COMMENT '问卷回答';

-- =============================================================
-- 初始化数据（所有账号初始密码均为 123456）
-- =============================================================
SET @pwd = '$2a$10$aUY5aO/12HDbGt0QVTuUY.NSCuf/q6FQeNFnI2egR7aAUm1kBL1wy';

INSERT INTO sys_admin (username, password, name, phone, email, status, create_time, update_time)
VALUES ('admin', @pwd, '王主任', '13800000001', 'admin@campus.edu.cn', 1, NOW(), NOW());

INSERT INTO hospital (id, name, address, phone, level, time_slots, description, status, create_time, update_time)
VALUES (1, '校医院（东区）', '西安市长安区学府大道 1 号', '029-88880001', '校医院',
        '08:00-10:00,10:00-12:00,14:00-16:00', '承担全校师生日常体检、门诊及健康宣教工作', 1, NOW(), NOW()),
       (2, '第一附属医院体检中心', '西安市碑林区兴庆路 88 号', '029-88880002', '三甲',
        '08:00-10:00,10:00-12:00', '综合三甲医院，可开展深度体检与专科检查', 1, NOW(), NOW()),
       (3, '社区卫生服务中心', '西安市雁塔区科技路 66 号', '029-88880003', '二甲',
        '09:00-11:00,14:00-17:00', '离家近、排队少，适合常规体检项目', 1, NOW(), NOW());

INSERT INTO doctor (username, password, name, gender, title, department, hospital_id, phone, email, introduction, status, create_time, update_time)
VALUES ('doctor01', @pwd, '李医生', '男', '主任医师', '内科', 1, '13900000001', 'li@campus.edu.cn', '擅长呼吸道感染、消化系统疾病诊治，从医 20 年', 1, NOW(), NOW()),
       ('doctor02', @pwd, '张医生', '女', '副主任医师', '心理科', 1, '13900000002', 'zhang@campus.edu.cn', '擅长青少年情绪障碍、睡眠问题的评估与干预', 1, NOW(), NOW()),
       ('doctor03', @pwd, '陈医生', '男', '主治医师', '骨科', 2, '13900000003', 'chen@campus.edu.cn', '擅长颈肩腰腿痛、运动损伤的康复治疗', 1, NOW(), NOW());

INSERT INTO banner (title, image_url, link_url, sort, status, remark, create_time, update_time)
VALUES ('关注健康，从一次体检开始', '/banners/banner1.png', '/student/appointment', 1, 1, '体检预约入口', NOW(), NOW()),
       ('校医院在线问诊，随时守护', '/banners/banner2.png', '/student/consultation', 2, 1, '健康问诊入口', NOW(), NOW()),
       ('心理健康问卷，了解自己的状态', '/banners/banner3.png', '/student/survey', 3, 1, '问卷调查入口', NOW(), NOW());

INSERT INTO checkup_type (name, price, items, description, suitable_crowd, status, create_time, update_time)
VALUES ('基础健康体检', 80.00, '身高体重,血压,心率,视力,血常规', '覆盖大学生常规体检项目，性价比高', '全体在校学生', 1, NOW(), NOW()),
       ('深度健康体检', 280.00, '基础项目,肝功能,肾功能,血脂,血糖,心电图,腹部彩超', '在基础项目上增加生化与影像检查', '有慢性病家族史的学生', 1, NOW(), NOW()),
       ('运动体能评估', 150.00, '身高体重,体脂率,肺活量,握力,柔韧性,平衡能力', '面向体育特长生及健身爱好者', '运动员、健身人群', 1, NOW(), NOW()),
       ('视力专项检查', 60.00, '裸眼视力,矫正视力,眼压,眼底检查', '针对用眼过度、视力下降的学生', '长期使用电子产品者', 1, NOW(), NOW());

INSERT INTO student (username, password, student_no, name, gender, birthday, phone, email, college, major, class_name, height, weight, blood_type, status, create_time, update_time)
VALUES ('2021001', @pwd, '2021001', '刘洋', '男', '2003-03-12', '13700000001', 'liuyang@stu.edu.cn', '计算机学院', '软件工程', '软工 2101', 175.0, 70.0, 'A', 1, NOW(), NOW()),
       ('2021002', @pwd, '2021002', '赵敏', '女', '2003-07-25', '13700000002', 'zhaomin@stu.edu.cn', '外国语学院', '英语', '英语 2102', 163.0, 52.0, 'B', 1, NOW(), NOW()),
       ('2021003', @pwd, '2021003', '孙浩', '男', '2002-11-05', '13700000003', 'sunhao@stu.edu.cn', '机械工程学院', '机械设计', '机械 2001', 180.0, 88.0, 'O', 1, NOW(), NOW()),
       ('2021004', @pwd, '2021004', '周婷', '女', '2003-01-18', '13700000004', 'zhouting@stu.edu.cn', '医学院', '护理学', '护理 2101', 165.0, 55.0, 'AB', 1, NOW(), NOW()),
       ('2021005', @pwd, '2021005', '吴磊', '男', '2003-09-02', '13700000005', 'wulei@stu.edu.cn', '经济管理学院', '会计学', '会计 2103', 172.0, 62.0, 'A', 1, NOW(), NOW());

INSERT INTO health_record (student_id, height, weight, bmi, blood_pressure, heart_rate, blood_sugar, vision_left, vision_right, allergy, medical_history, checkup_date, hospital_id, doctor_id, remark, create_time, update_time)
VALUES (1, 175.0, 70.0, 22.9, '118/76', 72, 5.2, 5.0, 4.9, '无', '无', '2026-09-15', 1, 1, '各项指标正常', NOW(), NOW()),
       (2, 163.0, 52.0, 19.6, '105/68', 78, 4.8, 4.6, 4.5, '青霉素过敏', '轻度贫血史', '2026-09-16', 1, 1, '视力偏低，注意用眼', NOW(), NOW()),
       (3, 180.0, 88.0, 27.2, '142/92', 88, 6.4, 4.8, 4.7, '无', '无', '2026-09-17', 2, 3, '血压偏高、体重超标', NOW(), NOW()),
       (4, 165.0, 55.0, 20.2, '110/70', 68, 4.9, 5.1, 5.1, '无', '无', '2026-10-08', 1, 2, '指标良好', NOW(), NOW()),
       (5, 172.0, 62.0, 21.0, '124/78', 92, 5.6, 4.4, 4.3, '海鲜过敏', '无', '2026-10-12', 3, 1, '近视加深，建议验光', NOW(), NOW());

INSERT INTO health_rating (student_id, record_id, level, score, suggestion, doctor_id, create_time, update_time)
VALUES (1, 1, 'A', 90, '身体状况良好，请继续保持规律作息与适量运动', 1, NOW(), NOW()),
       (2, 2, 'B', 75, '身体状况较好，个别指标需要关注；视力轻度下降，注意用眼卫生', 1, NOW(), NOW()),
       (3, 3, 'C', 57, '健康状况一般，建议按建议改善生活方式；体重超标，建议控制饮食并增加有氧运动；血压处于临界偏高状态，建议低盐饮食并监测血压', 3, NOW(), NOW()),
       (4, 4, 'A', 92, '身体状况良好，请继续保持规律作息与适量运动', 2, NOW(), NOW()),
       (5, 5, 'B', 73, '身体状况较好，个别指标需要关注；视力下降明显，建议验光配镜', 1, NOW(), NOW());

INSERT INTO consultation (student_id, doctor_id, title, content, status, diagnosis, severity, create_time, update_time)
VALUES (1, 1, '持续咳嗽三天', '咳嗽三天，夜间加重，偶有低热，无痰', 1, NULL, '普通', NOW() - INTERVAL 2 DAY, NOW()),
       (3, 3, '跑步后膝盖疼痛', '每次跑步超过 3 公里后右膝外侧疼痛，休息后缓解', 2, '髂胫束综合征，建议减少跑量并做拉伸放松，必要时康复科就诊', '较重', NOW() - INTERVAL 5 DAY, NOW()),
       (5, NULL, '长时间看电脑眼睛干涩', '每天用电脑 8 小时以上，眼睛干涩、酸胀，看远处模糊', 0, NULL, '普通', NOW(), NOW());

INSERT INTO consultation_message (consultation_id, sender_type, sender_id, sender_name, content, diagnosis_flag, create_time, update_time)
VALUES (1, 'STUDENT', 1, '刘洋', '咳嗽三天，夜间加重，偶有低热，无痰', 0, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 2 DAY),
       (1, 'DOCTOR', 1, '李医生', '近期是否有受凉或接触感冒人群？体温最高多少度？', 0, NOW() - INTERVAL 2 DAY + INTERVAL 30 MINUTE, NOW()),
       (1, 'STUDENT', 1, '刘洋', '上周淋过一次雨，体温最高 37.6 度', 0, NOW() - INTERVAL 2 DAY + INTERVAL 1 HOUR, NOW()),
       (1, 'DOCTOR', 1, '李医生', '考虑为上呼吸道感染，建议多休息、多饮温水，可服用连花清瘟，若体温超过 38.5 度请及时到校医院就诊。', 1, NOW() - INTERVAL 1 DAY, NOW()),
       (2, 'STUDENT', 3, '孙浩', '每次跑步超过 3 公里后右膝外侧疼痛，休息后缓解', 0, NOW() - INTERVAL 5 DAY, NOW()),
       (2, 'DOCTOR', 3, '陈医生', '髂胫束综合征，建议减少跑量并做拉伸放松，必要时康复科就诊', 1, NOW() - INTERVAL 5 DAY + INTERVAL 2 HOUR, NOW()),
       (3, 'STUDENT', 5, '吴磊', '每天用电脑 8 小时以上，眼睛干涩、酸胀，看远处模糊', 0, NOW(), NOW());

INSERT INTO checkup_appointment (student_id, checkup_type_id, hospital_id, appointment_date, time_slot, status, remark, audit_remark, doctor_id, create_time, update_time)
VALUES (1, 1, 1, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '08:00-10:00', 0, '希望上午体检，体检完还要上课', NULL, NULL, NOW(), NOW()),
       (2, 2, 2, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '10:00-12:00', 1, '想做一次全面检查', '已安排，请空腹前往', 1, NOW() - INTERVAL 1 DAY, NOW()),
       (3, 3, 1, DATE_ADD(CURDATE(), INTERVAL 5 DAY), '14:00-16:00', 1, '体育测试前评估体能', '已通过', 3, NOW() - INTERVAL 2 DAY, NOW()),
       (4, 4, 1, DATE_SUB(CURDATE(), INTERVAL 3 DAY), '09:00-11:00', 3, '视力复查', '体检已完成', 2, NOW() - INTERVAL 6 DAY, NOW());

INSERT INTO disease_prediction (student_id, symptoms, disease_name, probability, risk_level, suggestion, department, doctor_id, create_time, update_time)
VALUES (1, '咳嗽、低热、咽痛', '上呼吸道感染', 72.0, '中', '多休息、多饮温水，体温超过 38.5℃ 或症状加重请到呼吸内科就诊', '呼吸内科', 1, NOW() - INTERVAL 2 DAY, NOW()),
       (5, '眼睛干涩、视力下降、眼睛酸胀', '视力疲劳 / 屈光不正', 80.0, '低', '控制电子产品使用时长，每用眼 40 分钟休息 10 分钟', '眼科', NULL, NOW() - INTERVAL 1 DAY, NOW()),
       (3, '剧烈头痛、呕吐', '偏头痛 / 紧张性头痛', 60.0, '高', '症状中存在危险信号，请尽快前往医院就诊或拨打校医院急诊电话。', '神经内科', 3, NOW(), NOW());

INSERT INTO questionnaire (id, title, description, start_time, end_time, status, need_audit, create_time, update_time)
VALUES (1, '2026 年秋季学生健康状况调查', '本问卷用于了解同学们近期的身体与心理状态，请如实填写，结果仅用于健康管理与指导。',
        NOW() - INTERVAL 10 DAY, NOW() + INTERVAL 30 DAY, 1, 1, NOW() - INTERVAL 10 DAY, NOW());

INSERT INTO survey_question (id, questionnaire_id, title, type, sort, required, create_time, update_time)
VALUES (1, 1, '近一个月你平均每晚睡眠时长是？', 1, 1, 1, NOW(), NOW()),
       (2, 1, '你每周参加体育锻炼的次数是？', 1, 2, 1, NOW(), NOW()),
       (3, 1, '近两周你出现过以下哪些不适？（可多选）', 2, 3, 1, NOW(), NOW()),
       (4, 1, '你是否有过焦虑、情绪低落等困扰？', 1, 4, 1, NOW(), NOW()),
       (5, 1, '对于学校健康管理工作，你还有哪些建议？', 3, 5, 0, NOW(), NOW());

INSERT INTO survey_option (question_id, content, sort, create_time, update_time)
VALUES (1, '不足 6 小时', 1, NOW(), NOW()),
       (1, '6-7 小时', 2, NOW(), NOW()),
       (1, '7-8 小时', 3, NOW(), NOW()),
       (1, '8 小时以上', 4, NOW(), NOW()),
       (2, '几乎不锻炼', 1, NOW(), NOW()),
       (2, '1-2 次', 2, NOW(), NOW()),
       (2, '3-4 次', 3, NOW(), NOW()),
       (2, '5 次以上', 4, NOW(), NOW()),
       (3, '头痛头晕', 1, NOW(), NOW()),
       (3, '肠胃不适', 2, NOW(), NOW()),
       (3, '颈肩腰痛', 3, NOW(), NOW()),
       (3, '视力下降', 4, NOW(), NOW()),
       (3, '以上都没有', 5, NOW(), NOW()),
       (4, '经常有', 1, NOW(), NOW()),
       (4, '偶尔有', 2, NOW(), NOW()),
       (4, '几乎没有', 3, NOW(), NOW());

INSERT INTO survey_answer (questionnaire_id, student_id, answer_json, status, audit_remark, doctor_id, audit_time, create_time, update_time)
VALUES (1, 1, '[{"questionId":1,"title":"近一个月你平均每晚睡眠时长是？","answer":"7-8 小时"},{"questionId":2,"title":"你每周参加体育锻炼的次数是？","answer":"3-4 次"},{"questionId":3,"title":"近两周你出现过以下哪些不适？（可多选）","answer":"视力下降"},{"questionId":4,"title":"你是否有过焦虑、情绪低落等困扰？","answer":"偶尔有"},{"questionId":5,"title":"对于学校健康管理工作，你还有哪些建议？","answer":"希望增加夜间体检场次"}]',
        1, '作息与运动习惯良好，建议坚持并注意用眼卫生', 1, NOW(), NOW() - INTERVAL 2 DAY, NOW()),
       (1, 3, '[{"questionId":1,"title":"近一个月你平均每晚睡眠时长是？","answer":"不足 6 小时"},{"questionId":2,"title":"你每周参加体育锻炼的次数是？","answer":"1-2 次"},{"questionId":3,"title":"近两周你出现过以下哪些不适？（可多选）","answer":"颈肩腰痛,头痛头晕"},{"questionId":4,"title":"你是否有过焦虑、情绪低落等困扰？","answer":"经常有"},{"questionId":5,"title":"对于学校健康管理工作，你还有哪些建议？","answer":"建议开设减脂训练营"}]',
        0, NULL, NULL, NULL, NOW() - INTERVAL 1 DAY, NOW());
