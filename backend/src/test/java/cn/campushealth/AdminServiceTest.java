// 【后端测试】【体检排班】核对排班事务、按编号锁定参与医生及时间冲突回滚。
package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminServiceTest {
    private final Database db=spy(new Database(null,new ObjectMapper()));
    private final AuthService auth=mock(AuthService.class);
    private final PlatformTransactionManager transactions=mock(PlatformTransactionManager.class);
    private final TransactionStatus tx=new SimpleTransactionStatus();
    private final AdminService service=new AdminService(db,auth,new AppointmentService(db,null,auth,null,null),null,transactions,null);
    private final Actor admin=new Actor("A","a","admin","管理员","",false);
    private final Map<String,Object> slot=map("hospitalId","H","doctorId","D2","typeId","T",
        "date",today().plusDays(2).toString(),"start","10:00","end","11:00","status","开放","capacity",5);

    @BeforeEach void prepare(){
        when(transactions.getTransaction(any())).thenReturn(tx);
        doReturn(1).when(db).count(contains("FROM hospitals"),eq("H"));
        doReturn(1).when(db).count(contains("FROM exam_types"),eq("T"));
        doReturn(map("id","D2","hospital_id","H","role","doctor","enabled",true))
            .when(db).optional(contains("FROM sys_users"),eq("D2"));
        doReturn(null).when(db).optional(contains("FROM exam_schedules s"),any(Object[].class));
        doNothing().when(db).insert(anyString(),anyMap());
    }

    @Test void scheduleUsesReadCommittedAndLocksTeamInStableOrder(){
        slot.put("team",map("name","一组","members",List.of(
            map("doctorId","D2","items",List.of("height")),
            map("doctorId","D1","items",List.of("weight")))));
        doReturn(map("id","D1","hospital_id","other","role","doctor","enabled",true))
            .when(db).optional(contains("FROM sys_users"),eq("D1"));
        doReturn(0).when(db).update(contains("DELETE FROM exam_schedule_members"),anyString());
        var result=(Map<?,?>)service.save(admin,"schedules",null,slot);
        var order=inOrder(transactions,db);
        order.verify(transactions).getTransaction(argThat(d->d.getIsolationLevel()==TransactionDefinition.ISOLATION_READ_COMMITTED));
        order.verify(db).optional(contains("FOR UPDATE"),eq("D1"));
        order.verify(db).optional(contains("FOR UPDATE"),eq("D2"));
        order.verify(db).optional(contains("exam_schedule_members"),eq("D1"),eq("D1"),any(),any(),eq("11:00"),eq("10:00"));
        order.verify(db).optional(contains("exam_schedule_members"),eq("D2"),eq("D2"),any(),any(),eq("11:00"),eq("10:00"));
        order.verify(db).insert(eq("exam_schedules"),argThat(r->result.get("id").equals(r.get("id"))));
        order.verify(db,times(2)).insert(eq("exam_schedule_members"),anyMap());
        order.verify(transactions).commit(tx);
    }

    @Test void conflictingAssignmentReportsTheOccupiedTimeAndRollsBack(){
        doReturn(map("start_time","09:30","end_time","10:30"))
            .when(db).optional(contains("FROM exam_schedules s"),any(Object[].class));
        doReturn(map("name","值班医生")).when(db).one(contains("SELECT name FROM sys_users"),eq("D2"));
        var error=assertThrows(ApiException.class,()->service.save(admin,"schedules",null,slot));
        assertEquals(409,error.status);
        assertTrue(error.getMessage().contains("09:30–10:30"));
        verify(transactions).rollback(tx);
        verify(db,never()).insert(anyString(),anyMap());
        verifyNoInteractions(auth);
    }

    @Test void capacityCannotDropBelowOccupiedSlots(){
        doReturn(map("version",2,"reserved",3,"doctor_id","D2")).when(db).one(contains("FROM exam_schedules"),eq("Z"));
        slot.put("version",2);
        slot.put("capacity",2);
        var error=assertThrows(ApiException.class,()->service.save(admin,"schedules","Z",slot));
        assertEquals(400,error.status);
        assertTrue(error.getMessage().contains("已占名额"));
        verify(transactions).rollback(tx);
    }

    @Test void otherResourcesKeepDefaultTransactionSettings(){
        service.save(admin,"types",null,map("name","体检","description","说明","duration",10,"preparation","准备","enabled",true));
        verify(transactions).getTransaction(argThat(d->d.getIsolationLevel()==TransactionDefinition.ISOLATION_DEFAULT));
        verify(transactions).commit(tx);
        verify(db).insert(eq("exam_types"),argThat(row->Integer.valueOf(10).equals(row.get("duration"))));
    }
}
