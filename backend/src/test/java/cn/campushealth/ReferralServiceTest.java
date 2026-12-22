// 【后端测试】【院外转诊】检查已归档的问诊来源、转诊快照与健康档案关联。
package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static cn.campushealth.Database.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReferralServiceTest {
    private final Database db=spy(new Database(null,new ObjectMapper()));
    private final AuthService auth=mock(AuthService.class);
    private final ReferralService service=new ReferralService(db,auth);
    private final Actor doctor=new Actor("D","d","doctor","医生","H",false);
    private final Map<String,Object> body=map("sourceType","consultation","sourceId","C","hospitalId","E",
        "reason","进一步检查","instructions","携带报告");

    @Test void referralAndHealthRecordShareHospitalSnapshotAndReferralId(){
        doReturn(map("student_id","S","doctor_id","D")).when(db).one(contains("FROM consultations"),eq("C"));
        doReturn(1).when(db).count(contains("FROM sys_users"),eq("S"));
        var target=map("id","E","name","协作机构");
        doReturn(target).when(db).one(contains("FROM hospitals"),eq("E"));
        doNothing().when(db).insert(anyString(),anyMap());
        var saved=(Map<?,?>)service.create(doctor,body);
        var json=db.encode(target);
        verify(db).insert(eq("referrals"),argThat(row->saved.get("id").equals(row.get("id"))
            &&json.equals(row.get("hospital_snapshot"))&&"C".equals(row.get("source_id"))));
        verify(db).insert(eq("health_records"),argThat(row->saved.get("id").equals(row.get("source_id"))
            &&"S".equals(row.get("student_id"))&&row.get("values_json").toString().contains("协作机构")));
        verify(auth).audit(doctor,"保存院外转诊建议",saved.get("id").toString());
    }

    @Test void onlyAttendingDoctorCanReferAnActualConsultation(){
        var source=map("student_id","S","doctor_id","other");
        doReturn(source).when(db).one(contains("FROM consultations"),eq("C"));
        assertEquals(403,assertThrows(ApiException.class,()->service.create(doctor,body)).status);
        source.put("doctor_id","D");
        source.put("is_simulated",true);
        assertEquals(400,assertThrows(ApiException.class,()->service.create(doctor,body)).status);
        verify(db,never()).insert(anyString(),anyMap());
        verifyNoInteractions(auth);
    }
}
