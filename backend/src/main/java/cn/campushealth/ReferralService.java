package cn.campushealth;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 功能模块 · DeepSeek辅助问诊与转诊功能完善
@Service
public class ReferralService {
    final Database db;final AuthService auth;
    public ReferralService(Database db,AuthService auth){this.db=db;this.auth=auth;}
    @Transactional public Object create(Actor actor,Map<String,Object> body){
        actor.require("doctor");String kind=text(body,"sourceType",20),sourceId=text(body,"sourceId",48),hospital=text(body,"hospitalId",48);
        Map<String,Object> source;
        if(kind.equals("consultation"))source=db.one("SELECT student_id,doctor_id,is_simulated FROM consultations WHERE id=? AND status='已结束'",sourceId);
        else if(kind.equals("exam"))source=db.one("SELECT a.student_id,r.doctor_id,a.is_simulated FROM exam_results r JOIN appointments a ON a.id=r.appointment_id WHERE a.id=?",sourceId);
        else throw new ApiException(400,"请选择已完成体检或已归档问诊作为转诊依据。");
        if(!actor.id().equals(str(source,"doctor_id")))throw new ApiException(403,"只有本次检查或问诊的负责医生可以填写转诊建议。");
        require(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='student'",source.get("student_id"))==1,"该历史对象当前不是学生账号，请由管理员核对。");
        String id=record(str(source,"student_id"),actor.id(),kind,sourceId,hospital,text(body,"reason",1500),text(body,"instructions",1500),bool(source.get("is_simulated")),actor.name());
        auth.audit(actor,"保存院外转诊建议",id);return Map.of("id",id);
    }
    String record(String student,String doctor,String kind,String source,String hospital,String reason,String instructions,boolean simulated,String operator){
        var target=db.one("SELECT id,name,address,phone,hours FROM hospitals WHERE id=? AND service_kind='external' AND enabled=TRUE",hospital);
        String id=id("ZR");db.insert("referrals",map("id",id,"student_id",student,"doctor_id",doctor,"source_type",kind,"source_id",source,"hospital_id",hospital,"reason",reason,"instructions",instructions,"hospital_snapshot",db.encode(target),"created_at",now(),"is_simulated",simulated));
        db.insert("health_records",map("id",id("JK"),"student_id",student,"type","转诊建议","title",(simulated?"课程模拟 · ":"")+"院外进一步就诊建议","record_date",today().toString(),"source_id",id,"operator_name",operator,"summary",reason,"values_json",db.encode(map("referral",true,"hospital",target,"reason",reason,"instructions",instructions,"sourceType",kind,"sourceId",source,"isSimulated",simulated))));return id;
    }
}
