package cn.campushealth;

import java.util.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 功能模块 · DeepSeek辅助问诊与转诊功能完善
@Service
public class ConsultationAssistant {
    final Database db; final AiService ai; final DoctorPresence presence; final ConsultationService consultations;
    final AuthService auth; final TransactionTemplate transaction;final AssistantProgress progress;
    public ConsultationAssistant(Database db,AiService ai,DoctorPresence presence,ConsultationService consultations,AuthService auth,PlatformTransactionManager manager,AssistantProgress progress){this.progress=progress;this.db=db;this.ai=ai;this.presence=presence;this.consultations=consultations;this.auth=auth;transaction=new TransactionTemplate(manager);}
    @Transactional public Object configure(Actor actor,String id,Map<String,Object> body){
        actor.require("student");var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",id);consultations.readable(actor,id);
        conflict(active(c),"已结束或撤销的问诊不能设置 AI 候诊。");
        boolean enabled=bool(body.get("enabled"));db.update("UPDATE consultations SET ai_enabled=?,version=version+1 WHERE id=?",enabled,id);
        if(!enabled)db.update("UPDATE consultation_ai_runs SET status='skipped',updated_at=? WHERE consultation_id=? AND status='queued'",now(),id);
        else {
            var message=latest(id);
            if(message!=null&&str(message,"sender_role").equals("student")){
                db.update("UPDATE consultation_ai_runs SET status='queued',error_message='',updated_at=? WHERE source_message_id=? AND status='skipped' AND attempts<3",now(),message.get("id"));
                db.update("UPDATE consultation_ai_runs SET status='failed',error_message='本条消息已尝试三次，请补充新情况或等待医生。',updated_at=? WHERE source_message_id=? AND status='skipped' AND attempts>=3",now(),message.get("id"));
            }
        }
        auth.audit(actor,enabled?"开启AI候诊":"关闭AI候诊",id);return Map.of("enabled",enabled);
    }
    @Transactional public Object retry(Actor actor,String id){
        actor.require("student");var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",id);consultations.readable(actor,id);
        conflict(active(c)&&bool(c.get("ai_enabled")),"请先开启本次 AI 候诊。");
        var message=latest(id);conflict(message!=null&&str(message,"sender_role").equals("student"),"目前没有等待回复的学生消息。");
        conflict(db.update("UPDATE consultation_ai_runs SET status='queued',error_message='',updated_at=? WHERE source_message_id=? AND status='failed' AND attempts<3 AND updated_at<=DATE_SUB(CURRENT_TIMESTAMP(3),INTERVAL 5 SECOND)",now(),message.get("id"))==1,"请稍后重试；每条消息最多尝试三次。");return Map.of("message","已重新加入 AI 候诊队列。");
    }
    boolean active(Map<String,Object> c){return Set.of("待接诊","进行中").contains(str(c,"status"));}
    Map<String,Object> latest(String id){return db.optional("SELECT * FROM consultation_messages WHERE consultation_id=? ORDER BY id DESC LIMIT 1",id);}
    boolean eligible(Map<String,Object> c){return active(c)&&bool(c.get("ai_enabled"))&&!presence.online(str(c,"doctor_id"))&&db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND role='student' AND enabled=TRUE",c.get("student_id"))==1;}
    @Scheduled(fixedDelay=1000,initialDelay=1000) public void poll(){
        if(!ai.configured())return;
        db.update("UPDATE consultation_ai_runs SET status='queued',updated_at=? WHERE status='running' AND updated_at<DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 2 MINUTE)",now());
        var candidates=db.list("SELECT c.*,m.id AS message_id FROM consultations c JOIN consultation_messages m ON m.id=(SELECT MAX(id) FROM consultation_messages WHERE consultation_id=c.id) WHERE c.ai_enabled=TRUE AND c.status IN ('待接诊','进行中') AND m.sender_role='student' AND m.sent_at<DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 1 SECOND) AND NOT EXISTS (SELECT 1 FROM consultation_ai_runs r WHERE r.source_message_id=m.id) ORDER BY m.id LIMIT 20");
        for(var c:candidates)if(eligible(c))db.update("INSERT IGNORE INTO consultation_ai_runs(id,consultation_id,source_message_id,status,created_at,updated_at) VALUES(?,?,?,'queued',?,?)",id("AQ"),c.get("id"),c.get("message_id"),now(),now());
        for(var run:db.list("SELECT r.* FROM consultation_ai_runs r JOIN consultations c ON c.id=r.consultation_id WHERE (r.status='queued' OR (r.status='handed_off' AND r.attempts<3)) AND (c.status NOT IN ('待接诊','进行中') OR c.ai_enabled=FALSE OR NOT EXISTS (SELECT 1 FROM doctor_presence p JOIN sys_users u ON u.id=p.doctor_id WHERE p.doctor_id=c.doctor_id AND p.is_available=TRUE AND p.last_seen>DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 90 SECOND) AND u.enabled=TRUE AND u.role='doctor')) ORDER BY r.updated_at,r.id LIMIT 5")){
            var c=db.one("SELECT * FROM consultations WHERE id=?",run.get("consultation_id"));
            if(!eligible(c)){if(!active(c)||!bool(c.get("ai_enabled")))skip(run);continue;}
            if(!ai.ready(str(c,"student_id")))continue;
            var message=latest(str(c,"id"));if(message==null||!Objects.equals(message.get("id"),run.get("source_message_id"))){skip(run);continue;}
            if(db.update("UPDATE consultation_ai_runs SET status='running',attempts=attempts+1,updated_at=? WHERE id=? AND status=?",now(),run.get("id"),run.get("status"))!=1)continue;
            process(run,c);break;
        }
    }
    void skip(Map<String,Object> run){db.update("UPDATE consultation_ai_runs SET status='skipped',updated_at=? WHERE id=? AND status IN ('queued','handed_off')",now(),run.get("id"));}
    void process(Map<String,Object> run,Map<String,Object> original){
        try{
            require(db.count("SELECT COUNT(*) FROM consultation_ai_runs WHERE consultation_id=? AND status IN ('done','handed_off')",original.get("id"))<10,"本次 AI 候诊回复已达十次，请等待医生处理。");
            require(db.count("SELECT COUNT(*) FROM consultation_ai_runs r JOIN consultations c ON c.id=r.consultation_id WHERE c.student_id=? AND r.status IN ('done','handed_off') AND r.updated_at>DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 1 HOUR)",original.get("student_id"))<20,"本小时 AI 候诊回复较多，请稍后使用或等待医生。");
            Actor student=Actor.from(db.one("SELECT * FROM sys_users WHERE id=?",original.get("student_id")));
            progress.start(str(run,"id"));
            var answer=ai.waitingReply(student,original,(stage,text)->progress.update(str(run,"id"),stage,text));
            progress.update(str(run,"id"),"saving",str(answer,"reply"));
            transaction.executeWithoutResult(tx->{
                var c=db.one("SELECT * FROM consultations WHERE id=? FOR UPDATE",original.get("id"));
                var message=latest(str(c,"id"));
                if(!active(c)||!bool(c.get("ai_enabled"))||message==null||!Objects.equals(message.get("id"),run.get("source_message_id"))||db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND enabled=TRUE AND role='student'",c.get("student_id"))!=1){finish(run,"skipped",null,"");return;}
                if(!str(c,"doctor_id").isBlank())db.optional("SELECT doctor_id FROM doctor_presence WHERE doctor_id=? FOR UPDATE",c.get("doctor_id"));
                if(presence.online(str(c,"doctor_id"))){finish(run,"handed_off",str(answer,"doctorBrief"),"");return;}
                db.insert("consultation_messages",map("consultation_id",c.get("id"),"sender_id",null,"sender_role","ai","content","AI候诊参考，尚未经医生审核。\n"+str(answer,"reply"),"sent_at",now(),"ai_provider","DeepSeek","ai_model",ai.model));
                db.update("UPDATE consultations SET version=version+1 WHERE id=?",c.get("id"));finish(run,"done",str(answer,"doctorBrief"),"");
            });
        }catch(Exception e){String message=e instanceof ApiException?e.getMessage():"AI 暂时无法回复，消息已保留，请等待医生或稍后重试。";finish(run,"failed",null,message.length()>240?message.substring(0,240):message);}
    }
    void finish(Map<String,Object> run,String status,String brief,String error){progress.finish(str(run,"id"));db.update("UPDATE consultation_ai_runs SET status=?,doctor_brief=?,error_message=?,updated_at=? WHERE id=?",status,brief,error,now(),run.get("id"));}
}
