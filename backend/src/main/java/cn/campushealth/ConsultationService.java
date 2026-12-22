// 【后端】【在线问诊】处理学生发起、医生接诊、双方消息、撤回及病历归档。
package cn.campushealth;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 【后端】功能模块 · 问诊与健康档案模块基础开发
@Service
public class ConsultationService {
    final Database db;final AuthService auth;final DoctorPresence presence;
    public ConsultationService(Database db,AuthService auth,DoctorPresence presence){this.db=db;this.auth=auth;this.presence=presence;}
    public Map<String,Object> readable(Actor actor,String id){var c=db.one("SELECT * FROM consultations WHERE id=?",id);if(actor.role().equals("student")&&!actor.id().equals(str(c,"student_id")))throw new ApiException(403,"只能查看本人问诊。");if(actor.role().equals("doctor")&&!actor.id().equals(str(c,"doctor_id"))&&!str(c,"status").equals("待接诊"))throw new ApiException(403,"只能查看本人负责的问诊。");return c;}
    // 【后端】功能模块 · 在线问诊会话功能实现
    @Transactional public Object create(Actor actor,Map<String,Object> request){
        actor.require("student");
        String id=id("QZ"),content=text(request,"content",4000),subject=text(request,"subject",160);
        String examId=null;
        if(request.get("examAppointmentId")!=null){
            examId=text(request,"examAppointmentId",48);
            // 同一报告的请求串行校验，避免双击或同时在手机、电脑上发起重复问诊。
            var report=db.optional("""
                SELECT a.id FROM appointments a
                JOIN exam_results r ON r.appointment_id=a.id
                JOIN health_records h ON h.type='体检结果' AND h.source_id=a.id AND h.student_id=a.student_id
                WHERE a.id=? AND a.student_id=? AND a.status='已完成' AND a.is_simulated=FALSE FOR UPDATE
                """,examId,actor.id());
            require(report!=null,"请选择本人已归档的体检报告。");
            conflict(db.optional("SELECT id FROM consultations WHERE exam_appointment_id=? AND status IN ('待接诊','进行中') LIMIT 1 FOR UPDATE",examId)==null,
                    "这份报告已有问诊，请在原会话中继续沟通。");
        }
        db.insert("consultations",map("id",id,"student_id",actor.id(),"subject",subject,"description",content,
                "status","待接诊","created_at",now(),"ai_enabled",bool(request.get("aiEnabled")),"exam_appointment_id",examId));
        message(id,actor,content);
        auth.audit(actor,examId==null?"发起健康问诊":"带体检报告发起问诊",id);
        return Map.of("id",id);
    }
    void message(String id,Actor actor,String content){db.insert("consultation_messages",map("consultation_id",id,"sender_id",actor.id(),"sender_role",actor.role(),"content",content,"sent_at",now()));}
    // 【后端】功能模块 · 医生接诊与在线消息交互开发
    @Transactional public void accept(Actor actor,String id){actor.require("doctor");conflict(db.update("UPDATE consultations SET doctor_id=?,status='进行中',version=version+1 WHERE id=? AND status='待接诊' AND doctor_id IS NULL",actor.id(),id)==1,"该问诊已被接诊或撤销。");presence.resumeOnDuty(actor);auth.audit(actor,"接诊",id);}
    @Transactional public void reply(Actor actor,String id,Map<String,Object> request){actor.require("doctor","student");var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",id);readable(actor,id);conflict(str(c,"status").equals("进行中")||(actor.role().equals("student")&&str(c,"status").equals("待接诊")),"当前问诊不可追加消息。");if(actor.role().equals("doctor")&&!actor.id().equals(str(c,"doctor_id")))throw new ApiException(403,"只有负责医生可以回复。");if(actor.role().equals("doctor"))presence.resumeOnDuty(actor);message(id,actor,text(request,"content",4000));db.update("UPDATE consultations SET version=version+1 WHERE id=?",id);auth.audit(actor,"发送问诊回复",id);}
    @Transactional public void withdraw(Actor actor,String id){actor.require("student");readable(actor,id);conflict(db.update("UPDATE consultations SET status='已撤销',version=version+1 WHERE id=? AND student_id=? AND status='待接诊'",id,actor.id())==1,"只有待接诊问诊可以撤销。");auth.audit(actor,"撤销问诊",id);}
    // 【后端】功能模块 · 数据库事务与数据一致性完善
    @Transactional public void close(Actor actor,String id,Map<String,Object> request){actor.require("doctor");var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",id);if(!actor.id().equals(str(c,"doctor_id")))throw new ApiException(403,"只有负责医生可以结束问诊。");conflict(str(c,"status").equals("进行中"),"当前问诊不可结束。");String summary=text(request,"summary",4000);db.insert("clinical_notes",map("consultation_id",id,"doctor_id",actor.id(),"summary",summary,"created_at",now()));db.insert("health_records",map("id",id("JK"),"student_id",c.get("student_id"),"type","健康问诊","title",c.get("subject"),"record_date",today().toString(),"source_id",id,"operator_name",actor.name(),"summary",summary));db.update("UPDATE consultations SET status='已结束',version=version+1 WHERE id=?",id);auth.audit(actor,"结束问诊并归档",id);}
}
