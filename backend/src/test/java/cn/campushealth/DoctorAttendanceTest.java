// 【后端测试】【医生签到】使用固定时间核对在岗状态、接诊时间与医生名片展示。
package cn.campushealth;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DoctorAttendanceTest {
    private static final LocalDateTime CLOCK=LocalDateTime.of(2026,12,1,10,0);
    private final Database db=mock(Database.class);
    private final AuthService auth=mock(AuthService.class);
    private final DoctorPresence presence=mock(DoctorPresence.class);
    private final Actor doctor=new Actor("D","d","doctor","医生","H",false);
    private final DoctorAttendance service=new DoctorAttendance(db,auth,presence){
        @Override LocalDateTime localNow(){return CLOCK;}
    };
    private final Map<String,Object> shift=map("id","A","doctor_id","D","hospital_id","H","version",2,
        "checked_in_at",Timestamp.valueOf(CLOCK.minusHours(1)),"expected_end_at",Timestamp.valueOf(CLOCK.plusHours(2)));

    @ParameterizedTest
    @ValueSource(strings={"09:59","10:00","24:00","1:30","12:60"})
    void acceptsOnlyLaterTimesOnTheSameDay(String value){
        var error=assertThrows(ApiException.class,()->service.end(map("endTime",value)));
        assertEquals(400,error.status);
    }

    @Test void shiftEndsAtTheExactBoundaryAndManualCheckoutWins(){
        assertEquals("在岗接诊",service.view(shift).get("status"));
        shift.put("expected_end_at",Timestamp.valueOf(CLOCK));
        assertFalse(service.active(shift));
        assertEquals("时段已结束",service.view(shift).get("status"));
        shift.put("checked_out_at",Timestamp.valueOf(CLOCK.minusMinutes(5)));
        shift.put("end_reason","manual");
        assertEquals("已签退",service.view(shift).get("status"));
    }

    @Test void activeShiftBlocksDuplicateCheckInAndStaleVersionBlocksEdits(){
        when(db.one(contains("FROM sys_users"),eq("D"))).thenReturn(map("role","doctor","enabled",true,
            "registration_status","approved","hospital_id","H"));
        when(db.count(contains("FROM hospitals"),eq("H"))).thenReturn(1);
        when(db.optional(contains("FROM doctor_attendance"),eq("D"))).thenReturn(shift);
        var body=map("location","一楼","endTime","11:20","note","  接诊  ");
        assertEquals(409,assertThrows(ApiException.class,()->service.checkIn(doctor,body)).status);
        when(db.one(contains("FROM doctor_attendance"),eq("A"))).thenReturn(shift);
        body.put("version",1);
        assertEquals(409,assertThrows(ApiException.class,()->service.update(doctor,"A",body)).status);
        body.put("version",2);
        service.update(doctor,"A",body);
        verify(db).update(startsWith("UPDATE doctor_attendance SET expected_end_at"),
            eq(Timestamp.valueOf(CLOCK.plusMinutes(80))),eq("一楼"),eq("接诊"),eq("A"));
        verifyNoInteractions(presence);
    }

    @Test void newCheckInSetsPresenceAndExpiresOldShifts(){
        when(db.one(contains("FROM sys_users"),eq("D"))).thenReturn(map("role","doctor","enabled",true,
            "registration_status","approved","hospital_id","H"));
        when(db.count(contains("FROM hospitals"),eq("H"))).thenReturn(1);
        when(db.optional(contains("FROM doctor_attendance"),eq("D"))).thenReturn(null);
        var result=(Map<?,?>)service.checkIn(doctor,map("location","一楼","endTime","11:00"));
        verify(db).update(contains("end_reason='expired'"),eq("D"),eq(Timestamp.valueOf(CLOCK)));
        verify(db).insert(eq("doctor_attendance"),argThat(r->result.get("id").equals(r.get("id"))&&"D".equals(r.get("doctor_id"))));
        verify(presence).mark(doctor,true);
    }

    @Test void oldDepartmentAppearsInHistoryOnly(){
        shift.put("hospital_id","other");
        when(db.list(contains("FROM doctor_attendance"),eq("D"))).thenReturn(List.of(shift));
        var result=(Map<?,?>)service.mine(doctor);
        assertNull(result.get("current"));
        assertEquals(1,((List<?>)result.get("history")).size());
        assertNull(service.mine(new Actor("S","s","student","学生","",false)));
    }

    @Test void directoryKeepsThreeRelevantUpcomingSlotsAndReportsRemainingCapacity(){
        when(db.list(startsWith("SELECT u.id"))).thenReturn(List.of(map("id","D","hospital_id","H","name","医生")));
        when(db.list(contains("FROM doctor_attendance"),any(Timestamp.class))).thenReturn(List.of(shift));
        var slots=new ArrayList<Map<String,Object>>();
        for(int hour=10;hour<18;hour++){
            slots.add(map("id","s"+hour,"hospitalId",hour==11?"other":"H","doctorId","D","typeId",hour==12?"off":"T",
                "status",hour==13?"关闭":"开放","date","2026-12-01","end",hour+":00","capacity",8,"reserved",3));
        }
        var types=List.of(map("id","T","enabled",true,"name","体检"),map("id","off","enabled",false));
        var card=service.directory(slots,types,CLOCK).getFirst();
        assertEquals(true,card.get("onDuty"));
        var next=(List<?>)card.get("schedules");
        assertEquals(List.of("s14","s15","s16"),next.stream().map(s->((Map<?,?>)s).get("id")).toList());
        assertEquals(5,((Map<?,?>)next.getFirst()).get("remaining"));
    }

    @Test void previousShiftCannotToggleTheCurrentSession(){
        var status=new DoctorPresence(db);
        when(db.optional(startsWith("SELECT a.id"),eq("D"))).thenReturn(map("id","A","is_available",true,"online",true));
        var body=map("available",false,"attendanceId","old");
        assertEquals(409,assertThrows(ApiException.class,()->status.heartbeat(doctor,body)).status);
        verify(db,never()).update(anyString(),any(Object[].class));
        body.put("attendanceId","A");
        status.heartbeat(doctor,body);
        verify(db).update(contains("UPDATE is_available"),eq("D"),eq(false),any(Timestamp.class));
    }

    @Test void refreshingWhileAwayPreservesTheDoctorsChoice(){
        var status=new DoctorPresence(db);
        when(db.optional(startsWith("SELECT a.id"),eq("D"))).thenReturn(map("id","A","is_available",false,"online",false));
        var result=(Map<?,?>)status.heartbeat(doctor,Map.of());
        assertEquals(false,result.get("available"));
        verify(db).update(contains("UPDATE last_seen"),eq("D"),any(Timestamp.class));
        verify(db,never()).update(contains("UPDATE is_available"),any(Object[].class));
    }

    @Test void noShiftMeansNoAvailabilityEvenOnReconnect(){
        var status=new DoctorPresence(db);
        when(db.optional(anyString(),eq("D"))).thenReturn(null);
        assertFalse(status.online("D"));
        assertNull(((Map<?,?>)status.heartbeat(doctor,Map.of())).get("attendanceId"));
        status.resumeOnDuty(doctor);
        verify(db,never()).update(anyString(),any(Object[].class));
    }
}
