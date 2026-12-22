// 【后端测试】【风险复核】按角色核对复核详情、安排随访、学生反馈与完成后的状态保护。
package cn.campushealth;

import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RiskReviewServiceTest {
    private final Database db=mock(Database.class);
    private final AuthService auth=mock(AuthService.class);
    private final RiskReviewService service=new RiskReviewService(db,auth);
    private final Actor doctor=new Actor("D","d","doctor","医生","H",false);
    private final Actor student=new Actor("S","s","student","学生","",false);
    private final Actor admin=new Actor("A","a","admin","管理员","",false);
    private final Map<String,Object> review=map("doctor_id","D","student_id","S","version",2,"status","待复核",
        "appointment_id","AP","assessment_id","AS","evidence_json","data");

    @BeforeEach void prepare(){
        when(db.one(contains("FROM risk_reviews"),eq("R"))).thenReturn(review);
    }

    @Test void pendingEvidenceIsRestrictedToAssignedDoctor(){
        when(db.decode("data")).thenReturn(map("source","体检"));
        assertFalse(((Map<?,?>)service.detail(student,"R")).containsKey("evidence"));
        assertFalse(((Map<?,?>)service.detail(admin,"R")).containsKey("evidence"));
        assertEquals(map("source","体检"),((Map<?,?>)service.detail(doctor,"R")).get("evidence"));
        var other=new Actor("D2","d2","doctor","其他医生","H",false);
        assertEquals(403,assertThrows(ApiException.class,()->service.detail(other,"R")).status);
        review.put("status","待随访");
        assertTrue(((Map<?,?>)service.detail(student,"R")).containsKey("evidence"));
    }

    @Test void reassignmentRequiresAnotherDoctorFromTheSourceRecords(){
        var request=map("action","转交","doctorId","D2","version",2);
        assertEquals(400,assertThrows(ApiException.class,()->service.process(admin,"R",request)).status);
        when(db.list(contains("FROM sys_users"),eq("AP"),eq("AS"))).thenReturn(List.of(map("id","D2")));
        when(db.one(contains("SELECT name"),eq("D2"))).thenReturn(map("name","接手"));
        service.process(admin,"R",request);
        verify(db).update(startsWith("UPDATE risk_reviews"),eq("D2"),eq("待复核"),isNull(),eq("R"));
        verify(db).insert(eq("risk_review_events"),argThat(e->"转交".equals(e.get("action"))&&"A".equals(e.get("actor_id"))));
    }

    @Test void followupRequiresValidDateAndRecordsTheNextVersion(){
        var body=map("action","安排随访","note","  复查  ","version",2);
        for(String date:List.of("日期",today().minusDays(1).toString())){
            body.put("dueOn",date);
            assertEquals(400,assertThrows(ApiException.class,()->service.process(doctor,"R",body)).status);
        }
        String due=today().plusDays(1).toString();
        body.put("dueOn",due);
        service.process(doctor,"R",body);
        verify(db).update(startsWith("UPDATE risk_reviews"),eq("D"),eq("待随访"),eq(due),eq("R"));
        verify(db).insert(eq("risk_review_events"),argThat(e->Integer.valueOf(3).equals(e.get("version"))
            &&"复查".equals(e.get("note"))&&due.equals(e.get("due_on"))));
    }

    @Test void feedbackOnlyWhilePendingAndFinishedRecordsCannotChange(){
        var feedback=map("action","提交反馈","note","已有好转","version",2);
        assertEquals(409,assertThrows(ApiException.class,()->service.process(student,"R",feedback)).status);
        review.put("status","待随访");
        review.put("due_on",today().toString());
        service.process(student,"R",feedback);
        verify(db).update(startsWith("UPDATE risk_reviews"),eq("D"),eq("已反馈"),eq(today().toString()),eq("R"));
        review.put("version",3);
        review.put("status","已反馈");
        var finish=map("action","完成复核","note","已核对","version",2);
        assertEquals(409,assertThrows(ApiException.class,()->service.process(doctor,"R",finish)).status);
        finish.put("version",3);
        service.process(doctor,"R",finish);
        verify(db).update(startsWith("UPDATE risk_reviews"),eq("D"),eq("已完成"),isNull(),eq("R"));
        review.put("status","已完成");
        assertEquals(409,assertThrows(ApiException.class,()->service.process(doctor,"R",finish)).status);
    }
}
