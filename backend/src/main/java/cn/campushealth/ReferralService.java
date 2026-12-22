// 【后端】【院外转诊】将医生的转诊建议与已归档问诊、接收机构及学生记录关联。
package cn.campushealth;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 【后端】功能模块 · DeepSeek辅助问诊与转诊功能完善
@Service
public class ReferralService {
    final Database db;final AuthService auth;
    public ReferralService(Database db,AuthService auth){this.db=db;this.auth=auth;}
    @Transactional public Object create(Actor actor,Map<String,Object> body){
        actor.require("doctor");String kind=text(body,"sourceType",20),sourceId=text(body,"sourceId",48),hospital=text(body,"hospitalId",48);
        require(kind.equals("consultation"),"请先完成问诊并归档病历，再填写院外转诊建议。");
        var source=db.one("""
            SELECT c.student_id,c.doctor_id,c.is_simulated FROM consultations c
            JOIN clinical_notes n ON n.consultation_id=c.id AND n.doctor_id=c.doctor_id
            WHERE c.id=? AND c.status='已结束'
            """,sourceId);
        if(!actor.id().equals(str(source,"doctor_id")))throw new ApiException(403,"只有本次接诊医生可以填写转诊建议。");
        require(!bool(source.get("is_simulated")),"预置问诊记录不能用于转诊。");
        require(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='student'",source.get("student_id"))==1,"该历史对象当前不是学生账号，请由管理员核对。");
        String id=record(str(source,"student_id"),actor.id(),kind,sourceId,hospital,text(body,"reason",1500),text(body,"instructions",1500),false,actor.name());
        auth.audit(actor,"保存院外转诊建议",id);return Map.of("id",id);
    }
    String record(String student,String doctor,String kind,String source,String hospital,String reason,String instructions,boolean simulated,String operator){
        var target=db.one("SELECT id,name,address,phone,hours FROM hospitals WHERE id=? AND service_kind='external' AND enabled=TRUE",hospital);
        String id=id("ZR");db.insert("referrals",map("id",id,"student_id",student,"doctor_id",doctor,"source_type",kind,"source_id",source,"hospital_id",hospital,"reason",reason,"instructions",instructions,"hospital_snapshot",db.encode(target),"created_at",now(),"is_simulated",simulated));
        db.insert("health_records",map("id",id("JK"),"student_id",student,"type","转诊建议","title",(simulated?"课程模拟 · ":"")+"院外进一步就诊建议","record_date",today().toString(),"source_id",id,"operator_name",operator,"summary",reason,"values_json",db.encode(map("referral",true,"hospital",target,"reason",reason,"instructions",instructions,"sourceType",kind,"sourceId",source,"isSimulated",simulated))));return id;
    }
}
