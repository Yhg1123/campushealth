package cn.campushealth;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

@Service
public class ConsultationService {
    final Database db;final AuthService auth;final DoctorPresence presence;
    public ConsultationService(Database db,AuthService auth,DoctorPresence presence){this.db=db;this.auth=auth;this.presence=presence;}
    public Map<String,Object> readable(Actor actor,String id){var c=db.one("SELECT * FROM consultations WHERE id=?",id);requireReadable(actor,c);return c;}
    private void requireReadable(Actor actor,Map<String,Object> consultation) {
        if(actor.role().equals("student")&&!actor.id().equals(str(consultation,"student_id")))throw new ApiException(403,"只能查看本人问诊。");
        if(actor.role().equals("doctor")&&!actor.id().equals(str(consultation,"doctor_id"))&&!str(consultation,"status").equals("待接诊"))throw new ApiException(403,"只能查看本人负责的问诊。");
    }
    @Transactional public Object create(Actor actor,Map<String,Object> request){actor.require("student");String id=id("QZ"),content=text(request,"content",4000);db.insert("consultations",map("id",id,"student_id",actor.id(),"subject",text(request,"subject",160),"description",content,"status","待接诊","created_at",now(),"ai_enabled",bool(request.get("aiEnabled"))));message(id,actor,content);auth.audit(actor,"发起健康问诊",id);return Map.of("id",id);}
    void message(String id,Actor actor,String content){db.insert("consultation_messages",map("consultation_id",id,"sender_id",actor.id(),"sender_role",actor.role(),"content",content,"sent_at",now()));}
    @Transactional public void accept(Actor actor,String id){actor.require("doctor");conflict(db.update("UPDATE consultations SET doctor_id=?,status='进行中',version=version+1 WHERE id=? AND status='待接诊' AND doctor_id IS NULL",actor.id(),id)==1,"该问诊已被接诊或撤销。");presence.mark(actor,true);auth.audit(actor,"接诊",id);}
    @Transactional public void reply(Actor actor,String id,Map<String,Object> request){actor.require("doctor","student");var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",id);requireReadable(actor,c);conflict(str(c,"status").equals("进行中")||(actor.role().equals("student")&&str(c,"status").equals("待接诊")),"当前问诊不可追加消息。");if(actor.role().equals("doctor")&&!actor.id().equals(str(c,"doctor_id")))throw new ApiException(403,"只有负责医生可以回复。");if(actor.role().equals("doctor"))presence.mark(actor,true);message(id,actor,text(request,"content",4000));db.update("UPDATE consultations SET version=version+1 WHERE id=?",id);auth.audit(actor,"发送问诊回复",id);}
    @Transactional public void withdraw(Actor actor,String id){actor.require("student");readable(actor,id);conflict(db.update("UPDATE consultations SET status='已撤销',version=version+1 WHERE id=? AND student_id=? AND status='待接诊'",id,actor.id())==1,"只有待接诊问诊可以撤销。");auth.audit(actor,"撤销问诊",id);}
    @Transactional public void close(Actor actor,String id,Map<String,Object> request){actor.require("doctor");var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",id);if(!actor.id().equals(str(c,"doctor_id")))throw new ApiException(403,"只有负责医生可以结束问诊。");conflict(str(c,"status").equals("进行中"),"当前问诊不可结束。");String summary=text(request,"summary",4000);db.insert("clinical_notes",map("consultation_id",id,"doctor_id",actor.id(),"summary",summary,"created_at",now()));db.insert("health_records",map("id",id("JK"),"student_id",c.get("student_id"),"type","健康问诊","title",c.get("subject"),"record_date",today().toString(),"source_id",id,"operator_name",actor.name(),"summary",summary));db.update("UPDATE consultations SET status='已结束',version=version+1 WHERE id=?",id);auth.audit(actor,"结束问诊并归档",id);}
}
