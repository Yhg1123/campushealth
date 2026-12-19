package cn.campushealth;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditArchiveServiceTest {
    private final Database db = mock(Database.class);
    private final AuthService auth = mock(AuthService.class);
    private final MinioAuditStore store = mock(MinioAuditStore.class);
    private final AuditArchiveService service = new AuditArchiveService(db,auth,Optional.of(store));
    private final Actor admin = new Actor("a","admin","admin","管理员","",false);
    private final String date = "2025-01-01";

    @Test void restrictedAccountsCannotReadOrCreateArchives() {
        for (String role : List.of("student","doctor","admin")) {
            var user = new Actor("x","user",role,"","","admin".equals(role));
            assertEquals(403, assertThrows(ApiException.class, () -> service.list(user,date)).status);
            assertEquals(403, assertThrows(ApiException.class, () -> service.create(user,date)).status);
            assertEquals(403, assertThrows(ApiException.class, () -> service.read(user,date,"file")).status);
        }
        verifyNoInteractions(db,store);
    }

    @Test void rejectsInvalidDateAndObjectName() {
        for (String value : List.of("2025-02-29", Database.today().plusDays(1).toString()))
            assertEquals(400,assertThrows(ApiException.class, () -> service.create(admin,value)).status);
        assertEquals(400,assertThrows(ApiException.class, () -> service.read(admin,date,"../other")).status);
        verifyNoInteractions(db,store);
    }

    @Test void disabledStorageNeverReportsSuccessfulUpload() {
        var disabled = new AuditArchiveService(db,auth,Optional.empty());
        assertEquals(false, disabled.list(admin,date).get("enabled"));
        assertEquals(503,assertThrows(ApiException.class, () -> disabled.create(admin,date)).status);
        verifyNoInteractions(db,auth);
    }

    @Test void emptyDayProducesNoFile() {
        assertEquals(400,assertThrows(ApiException.class, () -> service.create(admin,date)).status);
        verifyNoInteractions(store,auth);
    }

    @Test void csvEscapesCellsAndOmitsPrivateColumns() {
        var row = Map.<String,Object>of("id", 7,"logged","2025-01-01 08:00:00","actor_id","A01",
                "action"," =SUM(1,2)","result","含\"引号\"\n换行","target","不应导出","operator_name","真实姓名");
        String content = new String(AuditArchiveService.csv(List.of(row)), StandardCharsets.UTF_8);
        assertTrue(content.startsWith("\uFEFF日志编号"));
        assertTrue(content.contains("\"' =SUM(1,2)\""));
        assertTrue(content.contains("\"含\"\"引号\"\" 换行\""));
        assertFalse(content.contains("不应导出"));
        assertFalse(content.contains("真实姓名"));
        assertEquals(2,content.lines().count());
    }

    @Test void successfulWritePrecedesAuditEntry() {
        when(db.list(anyString(),any(),any())).thenReturn(List.of(Map.of("id",1)));
        var result = service.create(admin,date);
        assertEquals(1, result.get("count"));
        var order = inOrder(store,auth);
        order.verify(store).save(eq(LocalDate.parse(date)),eq((java.util.UUID)result.get("id")),any(byte[].class));
        order.verify(auth).audit(admin,"归档操作日志",date + "/" + result.get("id"));
    }
}
