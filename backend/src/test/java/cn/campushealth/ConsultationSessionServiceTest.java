package cn.campushealth;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 验证在线问诊会话接口的角色范围、待接诊队列与详情权限。 */
class ConsultationSessionServiceTest {
    private final WorkspaceService views = mock(WorkspaceService.class);
    private final Database db = mock(Database.class);
    private final ConsultationSessionService service = new ConsultationSessionService(views, db);

    private static Actor actor(String id, String role) {
        return new Actor(id, id, role, "测试用户", "H001", false);
    }

    @Test
    void listIsScopedByRoleAndPendingQueueOnlyForDoctorsAndAdmins() {
        var student = actor("DEMO-S001", "student");
        var doctor = actor("DEMO-D001", "doctor");
        var admin = actor("ADMIN", "admin");
        var studentRows = List.of(Map.<String, Object>of("id", "QZ1", "studentId", "DEMO-S001"));
        var doctorRows = List.of(Map.<String, Object>of("id", "QZ1", "studentId", "DEMO-S001", "status", "待接诊"));
        var adminRows = List.of(Map.<String, Object>of("id", "QZ1"));
        when(views.consultations(student, "WHERE c.student_id=?", "DEMO-S001")).thenReturn(studentRows);
        when(views.consultations(doctor,
                "WHERE c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL)", "DEMO-D001")).thenReturn(doctorRows);
        when(views.consultations(admin, "")).thenReturn(adminRows);
        when(views.consultations(doctor, "WHERE c.status='待接诊' AND c.doctor_id IS NULL")).thenReturn(doctorRows);
        when(views.consultations(admin, "WHERE c.status='待接诊' AND c.doctor_id IS NULL")).thenReturn(adminRows);

        assertEquals(studentRows, service.list(student));
        assertEquals(doctorRows, service.list(doctor));
        assertEquals(adminRows, service.list(admin));
        assertEquals(doctorRows, service.pending(doctor));
        assertEquals(adminRows, service.pending(admin));

        var forbidden = assertThrows(ApiException.class, () -> service.pending(student));
        assertEquals(403, forbidden.status);
        verify(views).consultations(student, "WHERE c.student_id=?", "DEMO-S001");
        verify(views).consultations(doctor,
                "WHERE c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL)", "DEMO-D001");
        verify(views).consultations(admin, "");
        verify(views).consultations(doctor, "WHERE c.status='待接诊' AND c.doctor_id IS NULL");
        verify(views).consultations(admin, "WHERE c.status='待接诊' AND c.doctor_id IS NULL");
    }

    @Test
    void detailAndMessagesEnforceSessionRelationship() {
        var student = actor("DEMO-S001", "student");
        var doctor = actor("DEMO-D001", "doctor");
        var otherDoctor = actor("DEMO-D002", "doctor");
        var admin = actor("ADMIN", "admin");
        Map<String, Object> message = Map.of("id", 1L, "sender", "学生", "content", "咨询内容");
        Map<String, Object> session = Map.of("id", "QZ1", "studentId", "DEMO-S001", "doctorId", "DEMO-D001",
                "status", "进行中", "messages", List.of(message));

        when(views.consultations(student, "WHERE c.id=? AND c.student_id=?", "QZ1", "DEMO-S001"))
                .thenReturn(List.of(session));
        when(views.consultations(doctor,
                "WHERE c.id=? AND (c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL))", "QZ1", "DEMO-D001"))
                .thenReturn(List.of(session));
        when(views.consultations(admin, "WHERE c.id=?", "QZ1")).thenReturn(List.of(session));

        assertEquals(session, service.detail(student, "QZ1"));
        assertEquals(session, service.detail(doctor, "QZ1"));
        assertEquals(session, service.detail(admin, "QZ1"));
        assertEquals(List.of(message), service.messages(student, "QZ1"));
        assertEquals(List.of(message), service.messages(doctor, "QZ1"));

        when(views.consultations(otherDoctor,
                "WHERE c.id=? AND (c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL))", "QZ1", "DEMO-D002"))
                .thenReturn(List.of());
        when(db.count("SELECT COUNT(*) FROM consultations WHERE id=?", "QZ1")).thenReturn(1);
        var forbidden = assertThrows(ApiException.class, () -> service.detail(otherDoctor, "QZ1"));
        assertEquals(403, forbidden.status);
        assertThrows(ApiException.class, () -> service.messages(otherDoctor, "QZ1"));

        when(views.consultations(student, "WHERE c.id=? AND c.student_id=?", "NOT_EXISTS", "DEMO-S001"))
                .thenReturn(List.of());
        when(db.count("SELECT COUNT(*) FROM consultations WHERE id=?", "NOT_EXISTS")).thenReturn(0);
        var missing = assertThrows(ApiException.class, () -> service.detail(student, "NOT_EXISTS"));
        assertEquals(404, missing.status);
    }

    @Test
    void messagesSupportHistoryPaginationAndLimit() {
        var student = actor("DEMO-S001", "student");
        var messages = List.of(
                Map.<String, Object>of("id", 1L, "content", "第一条"),
                Map.<String, Object>of("id", 2L, "content", "第二条"),
                Map.<String, Object>of("id", 3L, "content", "医生回复"),
                Map.<String, Object>of("id", 4L, "content", "学生补充"),
                Map.<String, Object>of("id", 5L, "content", "最近消息"));
        Map<String, Object> session = Map.of("id", "QZ1", "studentId", "DEMO-S001", "status", "进行中",
                "messages", messages);
        when(views.consultations(student, "WHERE c.id=? AND c.student_id=?", "QZ1", "DEMO-S001"))
                .thenReturn(List.of(session));

        assertEquals(List.of(messages.get(0), messages.get(1)), service.messages(student, "QZ1", 3L, 2));
        assertEquals(List.of(messages.get(3), messages.get(4)), service.messages(student, "QZ1", null, 2));
        assertEquals(messages, service.messages(student, "QZ1", null, 500));
        assertEquals(messages, service.messages(student, "QZ1"));

        var invalid = assertThrows(ApiException.class, () -> service.messages(student, "QZ1", null, 0));
        assertEquals(400, invalid.status);

        when(views.consultations(student, "WHERE c.id=? AND c.student_id=?", "OTHER", "DEMO-S001"))
                .thenReturn(List.of());
        when(db.count("SELECT COUNT(*) FROM consultations WHERE id=?", "OTHER")).thenReturn(1);
        var forbidden = assertThrows(ApiException.class, () -> service.messages(student, "OTHER", null, 10));
        assertEquals(403, forbidden.status);
    }
}
