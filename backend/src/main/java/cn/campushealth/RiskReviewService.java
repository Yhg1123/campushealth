// 【后端】【风险复核】汇总体检和问卷依据，保存复核快照，流转医生意见与学生随访。
package cn.campushealth;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 【后端】功能模块 · 病情预测管理、异常复核与预警跟踪
@Service
public class RiskReviewService {
    private final Database db;
    private final AuthService auth;

    public RiskReviewService(Database db, AuthService auth) {
        this.db=db;
        this.auth=auth;
    }

    Map<String,Object> activeRule(String type) {
        return db.optional("""
            SELECT id,series_code AS seriesCode,name,type,version,enabled,description,scoring_method AS scoringMethod,
                applies_to AS appliesTo,source_note AS sourceNote,review_steps AS reviewSteps,revision_note AS revisionNote
            FROM assessment_rules WHERE enabled=TRUE AND type=? ORDER BY version DESC,id LIMIT 1
            """,type);
    }

    // 最早的课程样例早于 is_simulated 字段，不能作为本人的历史基线。
    private List<RiskEvidence.Exam> exams(String student, String trigger) {
        return db.list("""
            SELECT e.appointment_id,e.measured_on,e.height,e.weight,e.systolic,e.diastolic,
                   e.findings_json,h.title,h.values_json,e.doctor_id
            FROM exam_results e JOIN appointments a ON a.id=e.appointment_id
            JOIN health_records h ON h.source_id=a.id AND h.type='体检结果' AND h.student_id=a.student_id
            WHERE a.student_id=? AND a.status='已完成' AND a.is_simulated=FALSE AND a.id<>'YY20261118001'
              AND e.measured_on<=COALESCE((SELECT measured_on FROM exam_results WHERE appointment_id=?),?)
            ORDER BY e.measured_on DESC, (e.appointment_id=?) DESC,e.created_at DESC,e.appointment_id DESC
            """,student,trigger,today().toString(),trigger).stream().map(row->{
            var values=db.object(db.decode(row.get("values_json")));
            var findings=db.objects(db.decode(row.get("findings_json")));
            if(findings==null)findings=List.of();
            for(var item:findings)if(Set.of("pulse","vitalCapacity").contains(str(item,"key")))
                row.put(str(item,"key"),item.get("value"));
            return new RiskEvidence.Exam(str(row,"appointment_id"),LocalDate.parse(str(row,"measured_on")),
                str(row,"title"),row,findings,values!=null&&bool(values.get("recommendConsultation")));
        }).toList();
    }

    private Map<String,Object> latestSurvey(String student,String trigger) {
        var row=db.optional("""
            SELECT a.id,a.submission_id AS submissionId,a.score,a.level,a.rule_name AS scoringRule,
                   a.rule_snapshot,a.dimensions_json,a.question_snapshot,a.input_snapshot,
                   s.survey_snapshot,s.reviewer_id AS reviewerId,DATE_FORMAT(s.reviewed_at,'%Y-%m-%d %H:%i') AS reviewedAt
            FROM health_assessments a JOIN questionnaire_submissions s ON s.id=a.submission_id AND s.student_id=a.student_id
            WHERE a.student_id=? AND a.status='已归档' AND s.status='已通过' AND s.is_simulated=FALSE
            ORDER BY (a.id=?) DESC,s.reviewed_at DESC,a.id DESC LIMIT 1
            """,student,trigger);
        if(row==null)return null;
        var meta=db.object(db.decode(row.remove("survey_snapshot")));
        row.put("title",meta.get("title"));
        row.put("version",meta.get("version"));
        var dimensions=db.decode(row.remove("dimensions_json"));
        row.put("dimensions",dimensions==null?List.of():dimensions);
        // 只保留参与计分的题目和回答。原卷中的自由文本不进入复核任务。
        var rule=db.object(db.decode(row.remove("rule_snapshot")));
        var questions=db.objects(db.decode(row.remove("question_snapshot")));
        var answers=db.object(db.decode(row.remove("input_snapshot")));
        var evidence=new ArrayList<Map<String,Object>>();
        if(rule!=null && questions!=null && answers!=null && rule.get("evidence") instanceof List<?>) {
            for(var item:db.objects(rule.get("evidence"))) {
                String key=str(item,"questionId");
                for(var q:questions)if(key.equals(str(q,"id")))
                    evidence.add(map("title",q.get("title"),"answer",answers.get(key),
                        "position",item.get("position"),"optionCount",item.get("optionCount")));
            }
        }
        row.put("answers",evidence);
        return row;
    }

    private static String fingerprint(String data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch(NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    // 随问卷审核或体检归档同事务写入。手动评估使用同一套来源与规则，资料未变化时返回原记录。
    @Transactional
    // 【后端】【风险复核】生成时固定资料与规则快照，识别同一组依据是否已复核。
    public Map<String,Object> generate(Actor actor,String student,String trigger,String sourceId) {
        boolean manual=sourceId.isBlank();
        if(manual) {
            actor.require("student","admin");
            if(actor.role().equals("student") && !student.equals(actor.id()))throw new ApiException(403,"只能评估本人的资料。");
        } else actor.require("doctor");
        var rule=activeRule("风险提示");
        if(rule==null) {
            conflict(!manual,"管理员尚未启用风险提示规则。");
            return Map.of();
        }
        var profile=db.optional("""
            SELECT p.birth,IF(p.share_risk_history,p.medical_history,'') AS history
            FROM sys_users u LEFT JOIN student_profiles p ON u.id=p.user_id WHERE u.id=? AND u.role='student'
            """,student);
        if(profile==null) {
            require(!manual,"请选择学生账号。");
            return Map.of();
        }
        var exams=exams(student,sourceId);
        var survey=latestSurvey(student,sourceId);
        require(!exams.isEmpty()||survey!=null,"请先完成体检归档或一份可生成评估的问卷审核。");
        var latest=exams.isEmpty()?null:exams.getFirst();
        String examDoctor=latest==null?"":str(latest.readings(),"doctor_id");
        String reviewer=survey==null?"":str(survey,"reviewerId");
        String doctor=manual?examDoctor:actor.id();
        if(manual && db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND enabled=TRUE AND role='doctor'",doctor)==0) {
            doctor=reviewer;
            conflict(db.count("SELECT COUNT(*) FROM sys_users WHERE id=? AND enabled=TRUE AND role='doctor'",doctor)==1,
                "暂无在用的来源医生，请联系管理员核对。");
        }
        String history=str(profile,"history").strip();
        var evidence=RiskEvidence.collect(exams,str(profile,"birth"),history,survey,
            survey==null?List.of():db.objects(survey.get("dimensions")));
        var examIds=exams.stream().map(RiskEvidence.Exam::id).toList();
        var signature=fingerprint(db.encode(List.of(RiskEvidence.VERSION,rule.get("id"),examIds,
            survey==null?"":survey.get("id"),str(profile,"birth"),history)));
        String id=id("RF");
        int count=((List<?>)evidence.get("alerts")).size();
        db.update("""
            INSERT INTO risk_reviews(id,student_id,doctor_id,assessment_id,appointment_id,trigger_name,rule_id,
                                     rule_snapshot,evidence_json,fingerprint,alert_count)
            VALUES (?,?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE id=risk_reviews.id
            """,id,student,doctor,survey==null?null:survey.get("id"),latest==null?null:latest.id(),trigger,rule.get("id"),
            db.encode(RiskEvidence.rule(rule)),db.encode(evidence),signature,count);
        String saved=str(db.one("SELECT id FROM risk_reviews WHERE student_id=? AND fingerprint=? FOR UPDATE",student,signature),"id");
        if(id.equals(saved))auth.audit(actor,"生成风险复核任务",id,trigger+"，已保存评估依据与规则版本，等待医生复核");
        return map("id",saved,"created",id.equals(saved));
    }

    // 【后端】【病情预测】学生待复核时隐藏详细依据，医生发布意见后再显示相应内容。
    @Transactional(readOnly=true)
    // 【后端】【风险复核】查看详情前校验当前角色能否读取这条记录。
    public Object detail(Actor actor,String id) {
        var r=db.one("SELECT * FROM risk_reviews WHERE id=?",id);
        authorize(actor,r);
        boolean admin=actor.role().equals("admin");
        boolean pendingStudent=actor.role().equals("student") && "待复核".equals(r.get("status"));
        var events=db.list("""
            SELECT action,actor_name AS actor,note,DATE_FORMAT(due_on,'%Y-%m-%d') AS dueOn,
                   DATE_FORMAT(created_at,'%Y-%m-%d %H:%i') AS at,version
            FROM risk_review_events WHERE review_id=? ORDER BY version
            """,id);
        if(admin)for(var event:events)event.remove("note");
        var result=map("id",id,"version",r.get("version"),"events",events,"rule",db.decode(r.get("rule_snapshot")));
        if(!admin&&!pendingStudent)result.put("evidence",db.decode(r.get("evidence_json")));
        if(admin)result.put("candidates",candidates(r));
        return result;
    }

    // 转交限于本次输入来源的体检归档医生与问卷审核医生，不扩展健康档案权限。
    private List<String> candidates(Map<String,Object> r) {
        return db.list("""
            SELECT id FROM sys_users WHERE role='doctor' AND enabled=TRUE AND
              (id=(SELECT doctor_id FROM exam_results WHERE appointment_id=?)
               OR id=(SELECT s.reviewer_id FROM health_assessments a JOIN questionnaire_submissions s
                      ON s.id=a.submission_id WHERE a.id=?))
            """,r.get("appointment_id"),r.get("assessment_id")).stream().map(u->str(u,"id")).toList();
    }

    private void authorize(Actor actor,Map<String,Object> row) {
        // 【后端】【病情预测管理】校验任务可见范围，管理员可看进度，详细依据和意见正文另有限制。
        boolean allowed=switch(actor.role()) {
            case "admin" -> true;
            case "student" -> actor.id().equals(row.get("student_id"));
            case "doctor" -> actor.id().equals(row.get("doctor_id"));
            default -> false;
        };
        if(!allowed)throw new ApiException(403,"无权操作此复核记录。");
    }

    @Transactional
    // 【后端】【健康随访】处理复核意见、学生反馈与医生完成操作。
    public void process(Actor actor,String id,Map<String,Object> body) {
        var r=db.one("SELECT * FROM risk_reviews WHERE id=? FOR UPDATE",id);
        authorize(actor,r);
        require(body.get("version") instanceof Integer,"请重新打开复核记录后再提交。");
        int version=integer(body,"version",0,Integer.MAX_VALUE);
        conflict(version==((Number)r.get("version")).intValue(),"记录已更新，请重新核对。");
        String status=str(r,"status"),doctor=str(r,"doctor_id");
        conflict(!status.equals("已完成"),"已完成的复核记录不可修改。");
        String action=text(body,"action",16),note="";
        String due=r.get("due_on")==null?null:str(r,"due_on");
        switch(action) {
            case "转交" -> {
                actor.require("admin");
                String next=text(body,"doctorId",48);
                require(!next.equals(doctor)&&candidates(r).contains(next),"请选择参与本次体检或问卷的其他在用医生。");
                doctor=next;
                note="转交给"+db.one("SELECT name FROM sys_users WHERE id=?",doctor).get("name")+"医生";
            }
            case "提交反馈" -> {
                actor.require("student");
                // 【后端】【随访反馈】学生只能对待随访任务提交反馈，医生可继续安排或完成复核。
                conflict(status.equals("待随访"),"当前无需提交反馈。");
                note=note(body);
                status="已反馈";
            }
            // 【后端】 【风险复核】医生可直接完成复核并清除随访日期，选择安排随访时才需要日期。
            case "安排随访","完成复核" -> {
                actor.require("doctor");
                note=note(body);
                // 【后端】【完成复核】直接完成时无需日期，清除原有随访截止日并保留处理意见。
                if(action.equals("安排随访")) {
                    due=text(body,"dueOn",10);
                    try {
                        require(!LocalDate.parse(due).isBefore(today()),"随访日期不能早于今天。");
                    } catch(java.time.DateTimeException e) { throw new ApiException(400,"请填写有效的随访日期。"); }
                    status="待随访";
                } else {
                    status="已完成";
                    due=null;
                }
            }
            default -> throw new ApiException(400,"不支持此处理方式。");
        }
        db.update("UPDATE risk_reviews SET doctor_id=?,status=?,due_on=?,version=version+1,updated_at=CURRENT_TIMESTAMP(6) WHERE id=?",
            doctor,status,due,id);
        db.insert("risk_review_events",map("review_id",id,"version",version+1,"actor_id",actor.id(),
            "actor_name",actor.name(),"action",action,"note",note,"due_on",due));
        auth.audit(actor,"风险复核 · "+action,id,"风险跟踪进度已更新为"+status);
    }

    private static String note(Map<String,Object> body) {
        require(body.get("note") instanceof String && !str(body,"note").isBlank() && str(body,"note").length()<=1000,
            "请填写处理意见或反馈，最多 1000 字。");
        return str(body,"note").strip();
    }
}
