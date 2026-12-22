// 【后端】【预置资料】组织课程测试数据初始化，关联学生、医生、科室与示例业务记录。
package cn.campushealth;

import com.fasterxml.jackson.core.type.TypeReference;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

// 【后端】功能模块 · MySQL数据库初始化与配置
@Component
@org.springframework.core.annotation.Order(0)
public class SeedLoader implements ApplicationRunner {
    private final AppointmentNumbers numbers;
    final Database db;final AuthService auth;
    @Value("${campus.initial-password}") String password;
    long offset;
    public SeedLoader(Database db,AppointmentNumbers numbers,AuthService auth){this.db=db;this.numbers=numbers;this.auth=auth;}
    String day(Object value){return LocalDate.parse(value.toString().substring(0,10)).plusDays(offset).toString();}
    Timestamp time(Object value){String s=value.toString();if(s.length()==11)s="2026-"+s;return Timestamp.valueOf(LocalDateTime.parse(s.substring(0,16).replace(' ','T')).plusDays(offset));}
    List<Map<String,Object>> items(Map<String,Object> data,String key){return db.objects(data.get(key));}
    @Override @Transactional public void run(ApplicationArguments args)throws Exception{
        if(db.count("SELECT COUNT(*) FROM sys_users")>0)return;
        var wrapper=db.json.readValue(new ClassPathResource("seed.json").getInputStream(),new TypeReference<Map<String,Object>>(){});
        var data=db.object(wrapper.get("data"));offset=ChronoUnit.DAYS.between(LocalDate.parse(str(wrapper,"referenceDate")),today());
        for(var h:items(data,"hospitals"))db.insert("hospitals",map("id",h.get("id"),"name",h.get("name"),"address",h.get("address"),"phone",h.get("phone"),"hours",h.get("hours"),"enabled",h.get("enabled"),"service_kind",Set.of("H002","H003").contains(str(h,"id"))?"external":"campus"));
        String hash=auth.hashPassword(password);
        for(var u:items(data,"users")){
            String role=switch(str(u,"role")){case "学生"->"student";case "医生"->"doctor";default->"admin";};
            db.insert("sys_users",map("id",u.get("id"),"username",u.get("number"),"password_hash",hash,"name",u.get("name"),"role",role,"department",u.get("department"),"phone",u.get("phone"),"hospital_id",u.get("hospitalId"),"enabled",u.get("enabled")));
            if(role.equals("student"))db.insert("student_profiles",map("user_id",u.get("id")));
        }
        for(var t:items(data,"examTypes"))db.insert("exam_types",map("id",t.get("id"),"name",t.get("name"),"description",t.get("description"),"duration",t.get("duration"),"preparation",t.get("preparation"),"enabled",t.get("enabled")));
        for(var s:items(data,"schedules"))db.insert("exam_schedules",map("id",s.get("id"),"hospital_id",s.get("hospitalId"),"type_id",s.get("typeId"),"exam_date",day(s.get("date")),"start_time",s.get("start"),"end_time",s.get("end"),"capacity",s.get("capacity"),"reserved",0,"status",s.get("status")));
        for(var a:items(data,"appointments")){
            numbers.insert(map("id",a.get("id"),"student_id",a.get("studentId"),"schedule_id",a.get("scheduleId"),"status",a.get("status"),"reason",a.get("reason"),"created_at",time(a.get("createdAt")),"exam_date",a.get("examDate")==null?null:day(a.get("examDate"))));
            if(Set.of("待确认","已确认").contains(str(a,"status")))db.insert("appointment_slots",map("student_id",a.get("studentId"),"schedule_id",a.get("scheduleId"),"appointment_id",a.get("id")));
        }
        db.update("UPDATE exam_schedules SET reserved=(SELECT COUNT(*) FROM appointment_slots WHERE schedule_id=exam_schedules.id)");
        for(var c:items(data,"consultations")){
            db.insert("consultations",map("id",c.get("id"),"student_id",c.get("studentId"),"doctor_id",c.get("doctorId"),"subject",c.get("subject"),"description",c.get("description"),"status",c.get("status"),"created_at",time(c.get("createdAt"))));
            for(var m:db.objects(c.get("messages"))){boolean doctor=str(m,"sender").equals("医生");db.insert("consultation_messages",map("consultation_id",c.get("id"),"sender_id",doctor?c.get("doctorId"):c.get("studentId"),"sender_role",doctor?"doctor":"student","content",m.get("content"),"sent_at",time(m.get("at"))));}
            if(c.get("summary")!=null)db.insert("clinical_notes",map("consultation_id",c.get("id"),"doctor_id",c.get("doctorId"),"summary",c.get("summary"),"created_at",time(c.get("createdAt"))));
        }
        for(var s:items(data,"surveys")){
            db.insert("questionnaires",map("id",s.get("id"),"series_code",s.getOrDefault("seriesCode",s.get("id")),"title",s.get("title"),"description",s.get("description"),"version",s.get("version"),"status",s.get("status"),"start_date",day(s.get("start")),"end_date",day(s.get("end")),"reviewer_id",s.get("reviewerId"),"assessment_enabled",bool(s.get("assessmentEnabled"))));
            insertQuestions(str(s,"id"),db.objects(s.get("questions")));
        }
        for(var s:items(data,"submissions")){
            var metadata=db.object(s.get("surveySnapshot"));metadata.put("isSimulated",true);
            db.insert("questionnaire_submissions",map("id",s.get("id"),"questionnaire_id",s.get("surveyId"),"student_id",s.get("studentId"),"version",s.get("version"),"reviewer_id",metadata.get("reviewerId"),"is_simulated",true,"status",s.get("status"),"question_snapshot",db.encode(s.get("questionSnapshot")),"survey_snapshot",db.encode(metadata),"comment",s.get("comment"),"submitted_at",time(s.get("createdAt"))));
            for(var answer:db.object(s.get("answers")).entrySet())db.insert("questionnaire_answers",map("submission_id",s.get("id"),"question_code",answer.getKey(),"answer_json",db.encode(answer.getValue())));
            // Course examples do not occupy the real submission slot.
        }
        for(var r:items(data,"rules"))db.insert("assessment_rules",map("id",r.get("id"),"series_code",r.getOrDefault("seriesCode",r.get("id")),"name",r.get("name"),"type",r.get("type"),"version",r.get("version"),"enabled",r.get("enabled"),"description",r.get("description"),"scoring_method",r.get("scoringMethod")));
        for(var a:items(data,"assessments")){
            var source=items(data,"submissions").stream().filter(s->Objects.equals(s.get("id"),a.get("submissionId"))).findFirst().orElseThrow();
            db.insert("health_assessments",map("id",a.get("id"),"student_id",a.get("studentId"),"submission_id",a.get("submissionId"),"assessed_on",day(a.get("date")),"score",a.get("score"),"level",a.get("level"),"rule_name",a.get("rule"),"explanation",a.get("explanation"),"status",a.get("status"),"rule_snapshot",db.encode(items(data,"rules").getFirst()),"input_snapshot",db.encode(source.get("answers")),"question_snapshot",db.encode(source.get("questionSnapshot"))));
            db.insert("risk_predictions",map("id",id("FX"),"assessment_id",a.get("id"),"student_id",a.get("studentId"),"level",a.get("level"),"advice",a.get("risk"),"source_snapshot",db.encode(source.get("answers")),"created_at",time(a.get("date")+" 12:00")));
        }
        for(var r:items(data,"records"))db.insert("health_records",map("id",r.get("id"),"student_id",r.get("studentId"),"type",r.get("type"),"title",r.get("title"),"record_date",day(r.get("date")),"source_id",r.get("sourceId"),"operator_name",r.get("operator"),"summary",r.get("summary"),"values_json",r.get("values")==null?null:db.encode(r.get("values"))));
        var prior=items(data,"records").stream().filter(r->r.get("values")!=null&&str(r,"sourceId").equals("YY20261118001")).findFirst().orElseThrow();var values=db.object(prior.get("values"));
        db.insert("exam_results",map("appointment_id",prior.get("sourceId"),"doctor_id","D001","measured_on",day(prior.get("date")),"height",values.get("height"),"weight",values.get("weight"),"systolic",values.get("systolic"),"diastolic",values.get("diastolic"),"summary",prior.get("summary"),"created_at",time(prior.get("date")+" 12:00")));
        for(var b:items(data,"banners"))db.insert("homepage_banners",map("id",b.get("id"),"title",b.get("title"),"subtitle",b.get("subtitle"),"theme",b.get("theme"),"sort_order",b.get("sort"),"enabled",b.get("enabled")));
        auth.audit(null,"初始化六位组员测试资料","database");
    }
    public void insertQuestions(String questionnaireId,List<Map<String,Object>> questions){int i=0;for(var q:questions){String questionId=questionnaireId+":"+str(q,"id");db.insert("questionnaire_questions",map("id",questionId,"questionnaire_id",questionnaireId,"question_code",q.get("id"),"title",q.get("title"),"kind",q.get("type"),"required",bool(q.get("required")),"scoring_json",q.get("scoring")==null?null:db.encode(q.get("scoring")),"sort_order",i++));int j=0;for(Object option:(List<?>)q.get("options"))db.insert("questionnaire_options",map("question_id",questionId,"value",option.toString(),"sort_order",j++));}}
}
