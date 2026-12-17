package cn.campushealth;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

@Service
public class WorkspaceService {
    final Database db;final DoctorPresence presence;final DoctorAttendance attendance;final PosterService posters;
    public WorkspaceService(Database db,DoctorPresence presence,DoctorAttendance attendance,PosterService posters){this.db=db;this.presence=presence;this.attendance=attendance;this.posters=posters;}
    public List<Map<String,Object>> rows(String sql,Object...args){var rows=db.list(sql,args);for(var row:rows){for(var key:new ArrayList<>(row.keySet())){Object value=row.get(key);if(value instanceof Timestamp)row.put(key,format(value));else if(value instanceof java.sql.Date)row.put(key,value.toString());if(Set.of("enabled","assessmentEnabled","required","mustChangePassword","isSimulated","aiEnabled").contains(key))row.put(key,bool(value));}for(String field:List.of("values","questionSnapshot","surveySnapshot","ruleSnapshot","inputSnapshot","guide","scoring","dimensions","hospitalSnapshot")){if(row.get(field)!=null)row.put(field,db.decode(row.get(field)));}}return rows;}
    public static String roleLabel(String role){return switch(role){case "student"->"学生";case "doctor"->"医生";default->"管理员";};}
    public List<Map<String,Object>> users(String where,Object...args){var result=rows("SELECT id,name,username AS number,role,department,phone,hospital_id AS hospitalId,enabled,version,must_change_password AS mustChangePassword,registration_status AS registrationStatus,registration_note AS registrationNote,registration_requested_at AS registrationRequestedAt FROM sys_users "+where,args);for(var user:result)user.put("role",roleLabel(str(user,"role")));return result;}
    public Map<String,Object> profile(String id,boolean includePersonalHealthContext){var user=db.one("SELECT * FROM sys_users WHERE id=?",id);var profile=db.optional("SELECT * FROM student_profiles WHERE user_id=?",id);var result=map("id",id,"name",user.get("name"),"studentNo",user.get("username"),"className",user.get("department"),"phone",user.get("phone"),"gender",profile==null?"未填写":profile.get("gender"),"birth",profile==null?"":profile.get("birth"),"allergy",profile==null?"未填写":profile.get("allergy"),"emergency",profile==null?"未填写":profile.get("emergency"));if(includePersonalHealthContext&&profile!=null)result.putAll(map("medicalHistory",profile.get("medical_history"),"currentConcern",profile.get("current_concern")));return result;}
    public List<String> authorizedStudents(Actor actor){
        if(actor.role().equals("student"))return List.of(actor.id());
        if(actor.role().equals("admin"))return db.list("SELECT id FROM sys_users WHERE role='student' OR id IN (SELECT student_id FROM health_records) OR id IN (SELECT student_id FROM appointments) OR id IN (SELECT student_id FROM consultations)").stream().map(r->str(r,"id")).toList();
        return db.list("SELECT DISTINCT student_id FROM (SELECT student_id FROM consultations WHERE doctor_id=? AND is_simulated=FALSE UNION SELECT student_id FROM questionnaire_submissions WHERE reviewer_id=? AND is_simulated=FALSE UNION SELECT a.student_id FROM appointments a JOIN exam_schedules s ON s.id=a.schedule_id WHERE s.hospital_id=? AND (s.doctor_id=? OR s.doctor_id IS NULL) AND a.is_simulated=FALSE AND a.status IN ('已确认','已完成')) access_scope",actor.id(),actor.id(),actor.hospitalId(),actor.id()).stream().map(r->str(r,"student_id")).toList();
    }
    public void requireStudentAccess(Actor actor,String student){if(!authorizedStudents(actor).contains(student))throw new ApiException(403,"无权查看该学生的健康档案。");}
    public Map<String,Object> survey(String id){return surveys("WHERE id=?",id).getFirst();}
    public List<Map<String,Object>> surveys(String where,Object...args){
        var surveys=rows("SELECT id,series_code AS seriesCode,title,description,version,status,start_date AS start,end_date AS end,reviewer_id AS reviewerId,assessment_enabled AS assessmentEnabled,assessment_method AS assessmentMethod FROM questionnaires "+where+" ORDER BY version DESC,id",args);
        var questions=rows("SELECT id,questionnaire_id,question_code,title,kind,required,scoring_json AS scoring FROM questionnaire_questions ORDER BY sort_order,id");
        var options=db.list("SELECT question_id,value FROM questionnaire_options ORDER BY sort_order,id");
        for(var survey:surveys){var list=new ArrayList<Map<String,Object>>();for(var q:questions)if(Objects.equals(q.get("questionnaire_id"),survey.get("id"))){list.add(map("id",q.get("question_code"),"title",q.get("title"),"type",q.get("kind"),"required",q.get("required"),"scoring",q.get("scoring"),"options",options.stream().filter(o->Objects.equals(o.get("question_id"),q.get("id"))).map(o->o.get("value")).toList()));}survey.put("questions",list);}return surveys;
    }
    public List<Map<String,Object>> submissions(String where,Object...args){
        var submissions=rows("SELECT id,questionnaire_id AS surveyId,student_id AS studentId,version,reviewer_id AS reviewerId,status,question_snapshot AS questionSnapshot,survey_snapshot AS surveySnapshot,comment,submitted_at AS createdAt,reviewed_at AS reviewedAt,is_simulated AS isSimulated FROM questionnaire_submissions "+where+" ORDER BY submitted_at DESC,id DESC",args);
        var answers=db.list("SELECT submission_id,question_code,answer_json FROM questionnaire_answers");
        for(var s:submissions){var values=new LinkedHashMap<String,Object>();for(var answer:answers)if(Objects.equals(answer.get("submission_id"),s.get("id")))values.put(str(answer,"question_code"),db.decode(answer.get("answer_json")));s.put("answers",values);}return submissions;
    }
    public List<Map<String,Object>> consultations(Actor actor,String where,Object...args){
        var consultations=rows("SELECT c.id,c.student_id AS studentId,c.doctor_id AS doctorId,c.subject,c.description,c.status,c.created_at AS createdAt,c.version,c.is_simulated AS isSimulated,c.ai_enabled AS aiEnabled,n.summary FROM consultations c LEFT JOIN clinical_notes n ON n.consultation_id=c.id "+where+" ORDER BY c.created_at DESC,c.id DESC",args);
        var messages=rows("SELECT id,consultation_id,sender_id,sender_role,content,sent_at,ai_provider,ai_model FROM consultation_messages ORDER BY id");
        var messageSenders=db.list("SELECT id,name FROM sys_users");
        var runs=rows("SELECT consultation_id,source_message_id,status,doctor_brief,error_message,updated_at,attempts FROM consultation_ai_runs ORDER BY source_message_id DESC");
        for(var c:consultations){
            c.put("messages",messages.stream().filter(m->Objects.equals(m.get("consultation_id"),c.get("id"))).map(m->map("id",m.get("id"),"sender",switch(str(m,"sender_role")){case "doctor"->"医生";case "ai"->"AI助手";default->"学生";},"senderId",m.get("sender_id"),"senderRole",m.get("sender_role"),"senderName",messageSenders.stream().filter(u->Objects.equals(str(u,"id"),str(m,"sender_id"))).map(u->str(u,"name")).findFirst().orElse(switch(str(m,"sender_role")){case "doctor"->"医生";case "ai"->"智能候诊助手";default->"学生";}),"content",m.get("content"),"at",m.get("sent_at"),"sentAt",m.get("sent_at"),"provider",m.get("ai_provider"),"model",m.get("ai_model"))).toList());
            var run=runs.stream().filter(r->Objects.equals(r.get("consultation_id"),c.get("id"))).findFirst().orElse(null);
            c.put("assistant",map("enabled",c.get("aiEnabled"),"doctorOnline",presence.online(str(c,"doctorId")),"status",run==null?"idle":run.get("status"),"error",run==null?"":run.get("error_message"),"updatedAt",run==null?"":run.get("updated_at"),"sourceMessageId",run==null?null:run.get("source_message_id"),"attempts",run==null?0:run.get("attempts")));
            var brief=runs.stream().filter(r->Objects.equals(r.get("consultation_id"),c.get("id"))&&!str(r,"doctor_brief").isBlank()).findFirst().orElse(null);
            if(!actor.role().equals("student") && brief!=null)c.put("aiBrief",map("text",brief.get("doctor_brief"),"at",brief.get("updated_at"),"sourceMessageId",brief.get("source_message_id"),"example",str(brief,"status").equals("example")));
        }return consultations;
    }
    @Transactional(readOnly=true)
    public Map<String,Object> workspace(Actor actor){
        var result=new LinkedHashMap<String,Object>();boolean admin=actor.role().equals("admin"),student=actor.role().equals("student");
        var allowed=authorizedStudents(actor);
        result.put("profile",profile(actor.id(),student));
        result.put("healthFollowups",student?rows("SELECT id,trend,note,DATE_FORMAT(created_at,'%Y-%m-%d %H:%i') AS createdAt FROM health_followups WHERE student_id=? ORDER BY created_at DESC,id DESC LIMIT 12",actor.id()):List.of());
        var visibleUsers=admin?users("ORDER BY role,id"):student?users("WHERE id=? OR (role='doctor' AND enabled=TRUE)",actor.id()):users("WHERE id=? OR (role='doctor' AND enabled=TRUE) OR id IN (SELECT student_id FROM consultations WHERE doctor_id=? OR (status='待接诊' AND doctor_id IS NULL)) OR id IN (SELECT student_id FROM questionnaire_submissions WHERE reviewer_id=?) OR id IN (SELECT a.student_id FROM appointments a JOIN exam_schedules s ON s.id=a.schedule_id WHERE s.hospital_id=? AND (s.doctor_id=? OR s.doctor_id IS NULL))",actor.id(),actor.id(),actor.id(),actor.hospitalId(),actor.id());
        result.put("users",visibleUsers);
        result.put("doctorPresence",actor.role().equals("doctor")?presence.view(actor.id()):null);
        result.put("doctorAttendance",attendance.mine(actor));
        result.put("doctorAvailability",attendance.directory());
        result.put("hospitals",rows("SELECT id,name,address,phone,hours,enabled,version,service_kind AS kind,description FROM hospitals ORDER BY id"));
        result.put("examTypes",rows("SELECT id,name,description,duration,preparation,service_flow AS serviceFlow,enabled,version FROM exam_types ORDER BY id"));
        result.put("schedules",rows("SELECT id,hospital_id AS hospitalId,type_id AS typeId,exam_date AS date,start_time AS start,end_time AS end,capacity,reserved,status,doctor_id AS doctorId,checkin_location AS checkinLocation,notes,version FROM exam_schedules ORDER BY exam_date,start_time,id"));
        String appointmentScope=admin?"":student?" WHERE student_id=?":" WHERE schedule_id IN (SELECT id FROM exam_schedules WHERE hospital_id=? AND (doctor_id=? OR doctor_id IS NULL))";
        result.put("appointments",rows("SELECT id,student_id AS studentId,schedule_id AS scheduleId,status,reason,created_at AS createdAt,exam_date AS examDate,guide_snapshot AS guide,is_simulated AS isSimulated,(SELECT er.doctor_id FROM exam_results er WHERE er.appointment_id=appointments.id) AS resultDoctorId,version FROM appointments"+appointmentScope+" ORDER BY created_at DESC,id DESC",admin?new Object[]{}:student?new Object[]{actor.id()}:new Object[]{actor.hospitalId(),actor.id()}));
        result.put("consultations",admin?consultations(actor,""):student?consultations(actor,"WHERE c.student_id=?",actor.id()):consultations(actor,"WHERE c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL)",actor.id()));
        String placeholders=allowed.isEmpty()?"'__none__'":String.join(",",Collections.nCopies(allowed.size(),"?"));
        result.put("records",rows("SELECT id,student_id AS studentId,type,title,record_date AS date,source_id AS sourceId,operator_name AS operator,summary,values_json AS `values` FROM health_records WHERE student_id IN ("+placeholders+") ORDER BY record_date DESC,id DESC",allowed.toArray()));
        result.put("surveys",admin?surveys(""):student?surveys("WHERE status='已发布' OR id IN (SELECT questionnaire_id FROM questionnaire_submissions WHERE student_id=?)",actor.id()):surveys("WHERE reviewer_id=? OR id IN (SELECT questionnaire_id FROM questionnaire_submissions WHERE reviewer_id=?)",actor.id(),actor.id()));
        result.put("submissions",admin?submissions(""):submissions(student?"WHERE student_id=?":"WHERE reviewer_id=?",actor.id()));
        result.put("assessments",rows("SELECT a.id,a.student_id AS studentId,a.submission_id AS submissionId,a.assessed_on AS date,a.score,a.level,a.rule_name AS rule,a.explanation,a.status,a.rule_snapshot AS ruleSnapshot,a.input_snapshot AS inputSnapshot,a.question_snapshot AS questionSnapshot,r.advice AS risk,a.dimensions_json AS dimensions,s.is_simulated AS isSimulated,DATE_FORMAT(s.reviewed_at,'%Y-%m-%d %H:%i:%s') AS reviewedAt,s.reviewer_id AS reviewerId,s.survey_snapshot AS surveySnapshot FROM health_assessments a JOIN questionnaire_submissions s ON s.id=a.submission_id LEFT JOIN risk_predictions r ON r.assessment_id=a.id WHERE a.student_id IN ("+placeholders+") ORDER BY a.assessed_on DESC,s.reviewed_at DESC,a.id DESC",allowed.toArray()));
        result.put("referrals",rows("SELECT id,student_id AS studentId,doctor_id AS doctorId,source_type AS sourceType,source_id AS sourceId,hospital_id AS hospitalId,reason,instructions,hospital_snapshot AS hospitalSnapshot,created_at AS createdAt,is_simulated AS isSimulated FROM referrals"+(admin?"":student?" WHERE student_id=?":" WHERE doctor_id=?")+" ORDER BY created_at DESC,id DESC",admin?new Object[]{}:new Object[]{actor.id()}));
        result.put("rules",admin||!student?rows("SELECT id,series_code AS seriesCode,name,type,version,enabled,description,scoring_method AS scoringMethod FROM assessment_rules ORDER BY version DESC,id"):List.of());
        result.put("banners",posters.list(actor));
        result.put("logs",admin?rows("SELECT id,operator_name AS operator,action,target,result,occurred_at AS at FROM operation_logs ORDER BY id DESC LIMIT 1000"):List.of());
        var serverNow=java.time.LocalDateTime.now(ZONE);
        result.put("authorizedStudentIds",allowed);result.put("serverDate",serverNow.toLocalDate().toString());result.put("serverTime",serverNow.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));result.put("currentUser",actor.view());return result;
    }
}
