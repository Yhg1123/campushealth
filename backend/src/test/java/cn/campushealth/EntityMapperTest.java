package cn.campushealth;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** 使用 H2 验证问诊会话、消息记录与健康档案实体和 Mapper 的 SQL 映射。 */
class EntityMapperTest {
    static JdbcTemplate jdbc;
    static SqlSessionFactory factory;

    @BeforeAll
    static void setUp() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:campus_entity_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE consultations (id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, doctor_id VARCHAR(48), "
                + "subject VARCHAR(160) NOT NULL, description VARCHAR(4000) NOT NULL, status VARCHAR(16) NOT NULL, created_at TIMESTAMP NOT NULL, "
                + "version INT NOT NULL DEFAULT 0, ai_enabled BOOLEAN NOT NULL DEFAULT FALSE, is_simulated BOOLEAN NOT NULL DEFAULT FALSE)");
        jdbc.execute("CREATE TABLE consultation_messages (id BIGINT AUTO_INCREMENT PRIMARY KEY, consultation_id VARCHAR(48) NOT NULL, "
                + "sender_id VARCHAR(48), sender_role VARCHAR(16) NOT NULL, content VARCHAR(4000) NOT NULL, sent_at TIMESTAMP NOT NULL, "
                + "ai_provider VARCHAR(30) NOT NULL DEFAULT '', ai_model VARCHAR(80) NOT NULL DEFAULT '')");
        jdbc.execute("CREATE TABLE health_records (id VARCHAR(48) PRIMARY KEY, student_id VARCHAR(48) NOT NULL, type VARCHAR(40) NOT NULL, "
                + "title VARCHAR(200) NOT NULL, record_date DATE NOT NULL, source_id VARCHAR(48) NOT NULL, operator_name VARCHAR(80) NOT NULL, "
                + "summary VARCHAR(4000) NOT NULL, values_json CLOB, UNIQUE (type, source_id))");
        var configuration = new Configuration();
        configuration.setEnvironment(new Environment("test", new JdbcTransactionFactory(), ds));
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(ConsultationMapper.class);
        configuration.addMapper(ConsultationMessageMapper.class);
        configuration.addMapper(HealthRecordMapper.class);
        factory = new SqlSessionFactoryBuilder().build(configuration);
    }

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM consultation_messages");
        jdbc.update("DELETE FROM consultations");
        jdbc.update("DELETE FROM health_records");
    }

    @Test
    void consultationRoundTripAndAcceptOnce() {
        try (var session = factory.openSession(true)) {
            var mapper = session.getMapper(ConsultationMapper.class);
            var consultation = new Consultation();
            consultation.setId("QZ000000000000000000000001");
            consultation.setStudentId("DEMO-S001");
            consultation.setSubject("持续头痛咨询");
            consultation.setDescription("最近两天头痛伴随睡眠不足。");
            consultation.setStatus("待接诊");
            consultation.setCreatedAt(LocalDateTime.of(2026, 12, 15, 10, 30));
            consultation.setVersion(0);
            consultation.setAiEnabled(true);
            consultation.setSimulated(true);
            assertEquals(1, mapper.insert(consultation));

            Consultation found = mapper.findById(consultation.getId());
            assertEquals("DEMO-S001", found.getStudentId());
            assertNull(found.getDoctorId());
            assertEquals("持续头痛咨询", found.getSubject());
            assertEquals("待接诊", found.getStatus());
            assertEquals(LocalDateTime.of(2026, 12, 15, 10, 30), found.getCreatedAt());
            assertEquals(0, found.getVersion());
            assertTrue(found.isAiEnabled());
            assertTrue(found.isSimulated());

            assertEquals(1, mapper.findByStudentId("DEMO-S001").size());
            assertEquals(1, mapper.findByStatus("待接诊").size());
            assertTrue(mapper.findByDoctorId("DEMO-D001").isEmpty());

            assertEquals(1, mapper.accept(consultation.getId(), "DEMO-D001"));
            assertEquals(0, mapper.accept(consultation.getId(), "DEMO-D002"));
            Consultation accepted = mapper.findById(consultation.getId());
            assertEquals("DEMO-D001", accepted.getDoctorId());
            assertEquals("进行中", accepted.getStatus());
            assertEquals(1, accepted.getVersion());
            assertEquals(1, mapper.findByDoctorId("DEMO-D001").size());

            assertEquals(1, mapper.updateStatus(consultation.getId(), "已结束"));
            assertEquals("已结束", mapper.findById(consultation.getId()).getStatus());
            assertEquals(2, mapper.findById(consultation.getId()).getVersion());
        }
    }

    @Test
    void consultationMessageOrderAndGeneratedKey() {
        insertConsultation("QZ000000000000000000000002", "DEMO-S001");
        try (var session = factory.openSession(true)) {
            var mapper = session.getMapper(ConsultationMessageMapper.class);
            var first = new ConsultationMessage();
            first.setConsultationId("QZ000000000000000000000002");
            first.setSenderId("DEMO-S001");
            first.setSenderRole("student");
            first.setContent("希望预约医生了解用药。");
            first.setSentAt(LocalDateTime.of(2026, 12, 15, 11, 0));
            assertEquals(1, mapper.insert(first));
            assertNotNull(first.getId());

            var second = new ConsultationMessage();
            second.setConsultationId("QZ000000000000000000000002");
            second.setSenderRole("ai");
            second.setContent("AI候诊参考");
            second.setSentAt(LocalDateTime.of(2026, 12, 15, 11, 1));
            second.setAiProvider("DeepSeek");
            second.setAiModel("deepseek-chat");
            assertEquals(1, mapper.insert(second));
            assertNotNull(second.getId());

            List<ConsultationMessage> messages = mapper.findByConsultationId("QZ000000000000000000000002");
            assertEquals(2, messages.size());
            assertEquals("student", messages.get(0).getSenderRole());
            assertEquals("DEMO-S001", messages.get(0).getSenderId());
            assertEquals("", messages.get(0).getAiProvider());
            assertEquals("ai", messages.get(1).getSenderRole());
            assertNull(messages.get(1).getSenderId());
            assertEquals("DeepSeek", messages.get(1).getAiProvider());
            assertEquals("deepseek-chat", messages.get(1).getAiModel());

            ConsultationMessage latest = mapper.findLatestByConsultationId("QZ000000000000000000000002");
            assertEquals(second.getId(), latest.getId());
            assertEquals(second.getId(), mapper.findById(second.getId()).getId());
        }
    }

    @Test
    void healthRecordRoundTripAndSourceLookup() {
        insertConsultation("QZ000000000000000000000003", "DEMO-S002");
        try (var session = factory.openSession(true)) {
            var mapper = session.getMapper(HealthRecordMapper.class);
            var record = new HealthRecord();
            record.setId("JK000000000000000000000001");
            record.setStudentId("DEMO-S002");
            record.setType("健康问诊");
            record.setTitle("持续低热咨询");
            record.setRecordDate(LocalDate.of(2026, 12, 15));
            record.setSourceId("QZ000000000000000000000003");
            record.setOperatorName("冯医生");
            record.setSummary("已结束问诊并归档。");
            record.setValuesJson("{\"temperature\":37.8}");
            assertEquals(1, mapper.insert(record));

            var older = new HealthRecord();
            older.setId("JK000000000000000000000002");
            older.setStudentId("DEMO-S002");
            older.setType("体检结果");
            older.setTitle("入学体检");
            older.setRecordDate(LocalDate.of(2026, 9, 1));
            older.setSourceId("YY000000000000000000000001");
            older.setOperatorName("体检医生");
            older.setSummary("体检结果正常。");
            older.setValuesJson(null);
            assertEquals(1, mapper.insert(older));

            HealthRecord found = mapper.findById(record.getId());
            assertEquals("DEMO-S002", found.getStudentId());
            assertEquals("健康问诊", found.getType());
            assertEquals("持续低热咨询", found.getTitle());
            assertEquals(LocalDate.of(2026, 12, 15), found.getRecordDate());
            assertEquals("QZ000000000000000000000003", found.getSourceId());
            assertEquals("冯医生", found.getOperatorName());
            assertEquals("已结束问诊并归档。", found.getSummary());
            assertEquals("{\"temperature\":37.8}", found.getValuesJson());

            List<HealthRecord> records = mapper.findByStudentId("DEMO-S002");
            assertEquals(2, records.size());
            assertEquals(record.getId(), records.get(0).getId());
            assertNull(mapper.findById(older.getId()).getValuesJson());
            assertEquals(record.getId(), mapper.findBySource("健康问诊", record.getSourceId()).getId());
            assertNull(mapper.findBySource("健康问诊", "NOT_EXISTS"));
        }
    }

    static void insertConsultation(String id, String studentId) {
        jdbc.update("INSERT INTO consultations (id, student_id, subject, description, status, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                id, studentId, "问诊主题", "问诊描述", "待接诊", LocalDateTime.of(2026, 12, 15, 10, 0));
    }
}
