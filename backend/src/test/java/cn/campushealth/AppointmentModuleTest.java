package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AppointmentModuleTest {
    private final Database db = mock(Database.class);
    private final AppointmentService service = new AppointmentService(db, mock(AuthService.class), mock(CheckupGuide.class));
    private final Actor student = new Actor("S","","student","","",false);

    @Test void scheduleBoundaries() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:schedule;DB_CLOSE_DELAY=-1"));
        jdbc.execute("CREATE TABLE exam_schedules (start_time VARCHAR(5))");
        jdbc.execute("INSERT INTO exam_schedules VALUES ('11:59'), ('12:00'), ('17:59'), ('18:00')");
        for (var entry : Map.of("morning",List.of("11:59"),"afternoon",List.of("12:00","17:59"),
                "evening",List.of("18:00")).entrySet()) {
            assertEquals(entry.getValue(),jdbc.queryForList("SELECT start_time FROM exam_schedules s WHERE TRUE"
                    + AppointmentRepository.periodCondition(entry.getKey())+" ORDER BY start_time",String.class));
        }
        assertThrows(ApiException.class,()->AppointmentRepository.periodCondition("invalid"));
    }

    @Test void invalidDatesAndRolesCannotQuery() {
        var controller = new ScheduleQueryController(mock(AppointmentRepository.class));
        assertEquals(400,assertThrows(ApiException.class,()->controller.schedules(student,"2026-02-30","","","","")).status);
        assertEquals(403,assertThrows(ApiException.class,()->controller.schedules(
                new Actor("D","","doctor","","",false),"2030-01-01","","","","")).status);
    }

    @Test void bookingRejectsFullOrDuplicateSlot() {
        when(db.one(startsWith("SELECT s.hospital_id"),eq("slot"))).thenReturn(Database.map(
                "exam_date",Database.today().plusDays(1),"end_time","15:00","service_kind","campus",
                "hospital_enabled",true,"type_enabled",true,"status","开放"));
        assertEquals(409,assertThrows(ApiException.class,()->service.book(student,Map.of("scheduleId","slot"))).status);
        when(db.count(contains("appointment_slots"),eq("S"),eq("slot"))).thenReturn(1);
        assertTrue(assertThrows(ApiException.class,()->service.book(student,Map.of("scheduleId","slot"))).getMessage().contains("已预约"));
        verify(db,never()).insert(anyString(),anyMap());
    }

    @Test void cancellationChecksOwnerAndVersionBeforeQuotaRelease() {
        when(db.one(startsWith("SELECT schedule_id"),eq("A"))).thenReturn(Database.map("schedule_id","slot"));
        when(db.one(startsWith("SELECT s.hospital_id"),eq("slot"))).thenReturn(Database.map(
                "exam_date",Database.today(),"end_time","15:00"));
        var row = Database.map("id","A","schedule_id","slot","student_id","other","status","已确认","version",2);
        when(db.one(startsWith("SELECT * FROM appointments"),eq("A"))).thenReturn(row);
        var request=Database.map("version",1,"reason","调整时间");
        assertEquals(403,assertThrows(ApiException.class,()->service.cancel(student,"A",request)).status);
        row.put("student_id","S");
        assertEquals(409,assertThrows(ApiException.class,()->service.cancel(student,"A",request)).status);
        request.put("version",2);
        assertTrue(assertThrows(ApiException.class,()->service.cancel(student,"A",request)).getMessage().contains("截止"));
        verify(db,never()).update(anyString(),any(Object[].class));
    }

    @Test void disabledCacheUsesDatabase() {
        var cache=new ExamCatalogCache(new ObjectMapper(),"",6379,"");
        assertEquals(List.of(),cache.read(()->fail("disabled"),List::of));
    }

    @Test @EnabledIfEnvironmentVariable(named="CAMPUS_TEST_REDIS_PORT",matches="[0-9]+")
    void redisHitAndCatalogVersionChange() {
        var cache=new ExamCatalogCache(new ObjectMapper(),"127.0.0.1",Integer.parseInt(System.getenv("CAMPUS_TEST_REDIS_PORT")),"");
        var loads=new AtomicInteger();
        try {
            for(int version : List.of(1,1,2)) {
                var types=cache.read(()->List.of("E:"+version),()->{
                    loads.incrementAndGet();
                    return List.of(new AppointmentRepository.ExamType("E","测试项目","",30,"","",true,version));
                });
                assertEquals(version,types.getFirst().version());
            }
            assertEquals(2,loads.get());
        } finally { cache.close(); }
    }
}
