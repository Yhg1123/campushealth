// 【后端测试】【体检预约】核对预约、改期、确认、取消和过期时的名额与通知。真实并发由 test-backend.mjs 验证。
package cn.campushealth;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AppointmentServiceTest {
    private final Database db=mock(Database.class);
    private final AuthService auth=mock(AuthService.class);
    private final AppointmentNumbers numbers=mock(AppointmentNumbers.class);
    private final CheckupGuide guides=mock(CheckupGuide.class);
    private final AppointmentService service=new AppointmentService(db,numbers,auth,guides,null);
    private final Actor student=new Actor("S","s","student","学生","",false);
    private final Actor doctor=new Actor("D","d","doctor","医生","H",false);
    private final Actor admin=new Actor("A","a","admin","管理员","",false);
    private final Map<String,Object> request=map("version",2,"reason","时间调整");
    private final Map<String,Object> booking=map("id","B","student_id","S","schedule_id","Z","status","待确认","version",2);

    private Map<String,Object> slot(String id,int days){
        var row=map("id",id,"hospital_id","H","type_id","T","doctor_id","D","doctor_enabled",true,
            "doctor_hospital","H","status","开放","version",3,"service_kind","campus",
            "hospital_enabled",true,"type_enabled",true,"exam_date",today().plusDays(days).toString(),
            "start_time","09:00","end_time","10:00");
        when(db.one(startsWith("SELECT s.*"),eq(id))).thenReturn(row);
        return row;
    }

    private Map<String,Object> existing(int days){
        when(db.one(startsWith("SELECT schedule_id"),eq("B"))).thenReturn(booking);
        when(db.one(startsWith("SELECT * FROM appointments"),eq("B"))).thenReturn(booking);
        when(db.update(anyString(),any(Object[].class))).thenReturn(1);
        return slot("Z",days);
    }

    private void fails(int status,Executable action){
        assertEquals(status,assertThrows(ApiException.class,action).status);
    }

    @Test void invalidIdsAreRejectedBeforeAnyDatabaseRead(){
        for(Object value:new Object[]{null,42,false,List.of(),Map.of()," ","s".repeat(49)}){
            var body=map("scheduleId",value);
            fails(400,()->service.book(student,body));
            fails(400,()->service.reschedule(student,"B",body));
        }
        fails(403,()->service.book(doctor,map("scheduleId","Z")));
        verifyNoInteractions(db,numbers);
    }

    @ParameterizedTest
    @ValueSource(strings={"hospital_enabled","type_enabled","doctor_enabled"})
    void disabledServicesCannotBeBooked(String field){
        var row=slot("Z",2);
        row.put(field,false);
        fails(409,()->service.book(student,map("scheduleId","Z")));
        verifyNoInteractions(numbers);
    }

    @Test void inactiveSchedulesAndWrongDepartmentAreRejected(){
        var row=slot("Z",2);
        service.open(row);
        for(var pair:map("service_kind","external","status","关闭","doctor_hospital","other",
                "exam_date",today().minusDays(1).toString()).entrySet()){
            var old=row.put(pair.getKey(),pair.getValue());
            fails(409,()->service.open(row));
            row.put(pair.getKey(),old);
        }
    }

    @Test void fullOrDuplicateSlotNeverGetsANumber(){
        slot("Z",2);
        var body=map("scheduleId"," Z ");
        // 最后一份余号已被其他请求占用，条件更新返回零行。
        fails(409,()->service.book(student,body));
        verify(db).update(contains("reserved<capacity"),eq("Z"));
        when(db.count(contains("appointment_slots"),eq("S"),eq("Z"))).thenReturn(1);
        fails(409,()->service.book(student,body));
        verifyNoInteractions(numbers);
    }

    @Test void successfulBookingLinksSlotNumberGuideAndStudent(){
        slot("Z",2);
        when(db.update(contains("reserved<capacity"),eq("Z"))).thenReturn(1);
        when(numbers.insert(anyMap())).thenReturn("N01");
        var result=(Map<?,?>)service.book(student,map("scheduleId","Z"));
        assertEquals("N01",result.get("appointmentNumber"));
        verify(guides).forSchedule("Z");
        verify(db).insert("appointment_slots",map("student_id","S","schedule_id","Z","appointment_id",result.get("id")));
        verify(auth).audit(student,"提交体检预约",result.get("id").toString());
    }

    @Test void confirmationRequiresCurrentVersionAssignedDoctorAndPendingStatus(){
        var row=existing(3);
        fails(400,()->service.confirm(doctor,"B",Map.of()));
        fails(409,()->service.confirm(doctor,"B",map("version",1)));
        row.put("doctor_id","D2");
        fails(403,()->service.confirm(doctor,"B",request));
        service.confirm(admin,"B",request);
        verify(auth).audit(admin,"确认体检预约","B");
        booking.put("status","已确认");
        fails(409,()->service.confirm(admin,"B",request));
    }

    @Test void cancellationReturnsExactlyOneSlotAndCannotBeRepeated(){
        existing(3);
        service.cancel(student,"B",request);
        verify(db).update(startsWith("DELETE FROM appointment_slots"),eq("B"));
        verify(db).update(contains("reserved=reserved-1"),eq("Z"));
        verify(auth).audit(student,"取消体检预约","B");
        booking.put("status","已取消");
        fails(409,()->service.cancel(student,"B",request));
        booking.put("student_id","S2");
        fails(403,()->service.cancel(student,"B",request));
    }

    @Test void missingOccupancyBlocksReleaseBeforeChangingCapacity(){
        existing(3);
        when(db.update(startsWith("DELETE FROM appointment_slots"),eq("B"))).thenReturn(0);
        fails(409,()->service.reject(doctor,"B",request));
        verify(db,never()).update(contains("reserved=reserved-1"),eq("Z"));
        verifyNoInteractions(auth);
    }

    @Test void rescheduleChecksTargetBeforeReleaseAndRetainsOriginalReference(){
        existing(3);
        var next=slot("A",4);
        request.put("scheduleId","A");
        request.put("scheduleVersion",2);
        fails(409,()->service.reschedule(student,"B",request));
        request.put("scheduleVersion",3);
        next.put("type_id","other");
        fails(400,()->service.reschedule(student,"B",request));
        verify(db,never()).update(anyString(),any(Object[].class));
        next.put("type_id","T");
        when(numbers.insert(anyMap())).thenReturn("N02");
        var result=(Map<?,?>)service.reschedule(student,"B",request);
        assertEquals("N02",result.get("appointmentNumber"));
        verify(numbers).insert(argThat(row->"B".equals(row.get("previous_appointment_id"))&&"A".equals(row.get("schedule_id"))));
        verify(db).update(contains("reserved=reserved-1"),eq("Z"));
        verify(db).update(contains("reserved=reserved+1"),eq("A"));
    }

    @Test void futureVisitsCannotCheckInOrArriveInAdvance(){
        existing(2);
        booking.put("status","已确认");
        fails(409,()->service.checkIn(student,"B",request));
        fails(409,()->service.arrive(doctor,"B",request));
        verifyNoInteractions(auth);
    }

    @Test void expirationRechecksArrivalAndDistinguishesMissedVisits(){
        existing(-1);
        when(db.list(startsWith("SELECT a.id"),any(Object[].class))).thenReturn(List.of(map("id","B")));
        booking.put("status","已确认");
        booking.put("arrived_at",now());
        service.expireDue();
        verifyNoInteractions(auth);
        booking.remove("arrived_at");
        service.expireDue();
        verify(auth).audit(eq(null),eq("体检未到检"),eq("B"),contains("已释放名额"));
        booking.put("checked_in_at",now());
        service.expireDue();
        verify(auth).audit(eq(null),eq("体检预约过期"),eq("B"),contains("已报到"));
    }
}
