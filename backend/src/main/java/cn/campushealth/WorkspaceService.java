// 【后端】【工作台】按学生、医生、管理员角色装配首页数据，前端由 server-store.js 接收。
package cn.campushealth;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

@Service
public class WorkspaceService {
    final Database db;final DoctorPresence presence;final DoctorAttendance attendance;final PosterService posters;
    public WorkspaceService(Database db,DoctorPresence presence,DoctorAttendance attendance,PosterService posters){this.db=db;this.presence=presence;this.attendance=attendance;this.posters=posters;}
    private static final Set<String> BOOLEAN_FIELDS = Set.of("enabled","assessmentEnabled","required","mustChangePassword","isSimulated","aiEnabled","hasExamDraft","needsCorrection");
    private static final Set<String> JSON_FIELDS = Set.of("values","submittedDoctors","questionSnapshot","surveySnapshot","ruleSnapshot","inputSnapshot","guide","scoring","dimensions","hospitalSnapshot");

    // 同一次查询的列名与转换规则一致。直接生成接口字段，避免逐行复制列名和重复查找。
    public List<Map<String,Object>> rows(String sql,Object...args){
        return db.jdbc.query(sql, rs -> {
            var result = new ArrayList<Map<String,Object>>();
            var meta = rs.getMetaData();
            int count = meta.getColumnCount();
            var keys = new String[count];
            var booleans = new boolean[count];
            var json = new boolean[count];
            for(int i=0;i<count;i++){
                keys[i] = JdbcUtils.lookupColumnName(meta,i+1);
                booleans[i] = BOOLEAN_FIELDS.contains(keys[i]);
                json[i] = JSON_FIELDS.contains(keys[i]);
            }
            while(rs.next()){
                var row = LinkedHashMap.<String,Object>newLinkedHashMap(count);
                for(int i=0;i<count;i++){
                    Object value = JdbcUtils.getResultSetValue(rs,i+1);
                    if(booleans[i]) value = bool(value);
                    else if(json[i]) value = db.decode(value);
                    else if(value instanceof Timestamp) value = format(value);
                    else if(value instanceof java.sql.Date) value = value.toString();
                    row.put(keys[i],value);
                }
                result.add(row);
            }
            return result;
        },args);
    }
    public static String roleLabel(String role){return switch(role){case "student"->"学生";case "doctor"->"医生";default->"管理员";};}
    // 【后端】【医生管理】从账号表读取医生所属科室和外聘来源，管理端按角色筛选后展示。
    public List<Map<String,Object>> users(String where,Object...args){var result=rows("SELECT id,name,username AS number,role,department,phone,hospital_id AS hospitalId,external_hospital_id AS externalHospitalId,enabled,version,must_change_password AS mustChangePassword,registration_status AS registrationStatus,registration_note AS registrationNote,registration_requested_at AS registrationRequestedAt FROM sys_users "+where,args);for(var user:result)user.put("role",roleLabel(str(user,"role")));return result;}
    // 【后端】【个人资料】按读取场景决定是否带出个人病史、当前关注及分享意愿。
    // 【后端】 【健康画像】个人资料提供性别及按权限可见的背景信息，画像展示逻辑在前端。
    public Map<String,Object> profile(String id, boolean includePersonalHealthContext){
        return profileView(id,includePersonalHealthContext,profileRow(id,includePersonalHealthContext,false));
    }

    // 【后端】【健康首页】随本人资料一次检查各类记录是否存在，避免空列表分别往返数据库。
    // 这些标记只在当前工作台的只读事务中使用，不加入共享目录或返回给前端。
    private static final String STUDENT_ACTIVITY = """
        ,EXISTS(SELECT 1 FROM health_followups WHERE student_id=u.id) AS hasFollowups
        ,EXISTS(SELECT 1 FROM appointments WHERE student_id=u.id) AS hasAppointments
        ,EXISTS(SELECT 1 FROM consultations WHERE student_id=u.id) AS hasConsultations
        ,EXISTS(SELECT 1 FROM health_records WHERE student_id=u.id) AS hasRecords
        ,EXISTS(SELECT 1 FROM questionnaire_submissions WHERE student_id=u.id) AS hasSubmissions
        ,EXISTS(SELECT 1 FROM health_assessments WHERE student_id=u.id) AS hasAssessments
        ,EXISTS(SELECT 1 FROM risk_reviews WHERE student_id=u.id) AS hasRiskReviews
        ,EXISTS(SELECT 1 FROM referrals WHERE student_id=u.id) AS hasReferrals
        """;

    private Map<String,Object> profileRow(String id, boolean includePersonalHealthContext, boolean checkActivity){
        String context = includePersonalHealthContext ? ",p.medical_history,p.current_concern,p.share_risk_history" : "";
        return db.one("SELECT u.name,u.username,u.department,u.phone,p.user_id,p.gender,p.birth,p.allergy,p.emergency"
            +context+(checkActivity?STUDENT_ACTIVITY:"")+" FROM sys_users u LEFT JOIN student_profiles p ON p.user_id=u.id WHERE u.id=?",id);
    }
    private Map<String,Object> profileView(String id, boolean includePersonalHealthContext, Map<String,Object> user){
        boolean hasProfile = user.get("user_id")!=null;
        var result = map("id",id,"name",user.get("name"),"studentNo",user.get("username"),
            "className",user.get("department"),"phone",user.get("phone"),
            "gender",hasProfile?user.get("gender"):"未填写","birth",hasProfile?user.get("birth"):"",
            "allergy",hasProfile?user.get("allergy"):"未填写","emergency",hasProfile?user.get("emergency"):"未填写");
        if(includePersonalHealthContext && hasProfile){
            result.put("shareRiskHistory",bool(user.get("share_risk_history")));
            result.put("medicalHistory",user.get("medical_history"));
            result.put("currentConcern",user.get("current_concern"));
        }
        return result;
    }
    // 【后端】功能模块 · 多角色权限控制功能开发
    // 【后端】【健康档案】汇总当前用户可查看的学生范围，供列表与详情校验复用。
    // 【后端】【授权健康档案】按接诊、审核与体检业务关系确定医生能够查阅的学生范围。
    public List<String> authorizedStudents(Actor actor){
        if(actor.role().equals("student"))return List.of(actor.id());
        if(actor.role().equals("admin"))return db.list("SELECT id FROM sys_users WHERE role='student' OR id IN (SELECT student_id FROM health_records) OR id IN (SELECT student_id FROM appointments) OR id IN (SELECT student_id FROM consultations)").stream().map(r->str(r,"id")).toList();
        return db.list("SELECT DISTINCT student_id FROM (SELECT student_id FROM consultations WHERE doctor_id=? AND is_simulated=FALSE UNION SELECT student_id FROM questionnaire_submissions WHERE reviewer_id=? AND is_simulated=FALSE UNION SELECT a.student_id FROM appointments a JOIN exam_schedules s ON s.id=a.schedule_id WHERE s.hospital_id=? AND (s.doctor_id=? OR s.doctor_id IS NULL) AND a.is_simulated=FALSE AND a.status IN ('已确认','已完成')) access_scope",actor.id(),actor.id(),actor.hospitalId(),actor.id()).stream().map(r->str(r,"student_id")).toList();
    }
    // 【后端】 【健康档案】按学生编号查询详情时再次核对身份和访问范围。
    public void requireStudentAccess(Actor actor,String student){if(!authorizedStudents(actor).contains(student))throw new ApiException(403,"无权查看该学生的健康档案。");}
    public Map<String,Object> survey(String id){return surveys("WHERE id=?",id).getFirst();}
    // 【后端】【健康问卷】按问卷编号组装题目与选项，提交历史另读答卷快照。
    public List<Map<String,Object>> surveys(String where,Object...args){
        var surveys=rows("SELECT id,series_code AS seriesCode,title,description,version,status,start_date AS start,end_date AS end,reviewer_id AS reviewerId,assessment_enabled AS assessmentEnabled,assessment_method AS assessmentMethod FROM questionnaires "+where+" ORDER BY version DESC,id",args);
        var questions=rows("SELECT id,questionnaire_id,question_code,title,kind,required,scoring_json AS scoring FROM questionnaire_questions ORDER BY sort_order,id");
        var options = new HashMap<Object,List<Object>>();
        for(var option:db.list("SELECT question_id,value FROM questionnaire_options ORDER BY sort_order,id")){
            options.computeIfAbsent(option.get("question_id"),k->new ArrayList<>()).add(option.get("value"));
        }
        var bySurvey = new HashMap<Object,List<Map<String,Object>>>();
        for(var q:questions){
            bySurvey.computeIfAbsent(q.get("questionnaire_id"),k->new ArrayList<>()).add(map(
                "id",q.get("question_code"),"title",q.get("title"),"type",q.get("kind"),"required",q.get("required"),
                "scoring",q.get("scoring"),"options",options.getOrDefault(q.get("id"),List.of())));
        }
        for(var survey:surveys) survey.put("questions",bySurvey.getOrDefault(survey.get("id"),List.of()));
        return surveys;
    }
    // 【后端】功能模块 · 问卷版本管理与历史记录功能完善
    // 【后端】【问卷回答】按提交时的题目快照读取回答及审核意见，保留旧版本。
    public List<Map<String,Object>> submissions(String where,Object...args){
        var submissions=rows("SELECT id,questionnaire_id AS surveyId,student_id AS studentId,version,reviewer_id AS reviewerId,status,question_snapshot AS questionSnapshot,survey_snapshot AS surveySnapshot,comment,submitted_at AS createdAt,reviewed_at AS reviewedAt,is_simulated AS isSimulated FROM questionnaire_submissions "+where+" ORDER BY submitted_at DESC,id DESC",args);
        if(submissions.isEmpty()) return submissions;
        String scope = where.isBlank() ? "" : " WHERE submission_id IN (SELECT id FROM questionnaire_submissions "+where+")";
        var answers = new HashMap<Object,Map<String,Object>>();
        for(var item:db.list("SELECT submission_id,question_code,answer_json FROM questionnaire_answers"+scope,args)){
            answers.computeIfAbsent(item.get("submission_id"),k->new LinkedHashMap<>())
                .put(str(item,"question_code"),db.decode(item.get("answer_json")));
        }
        for(var submission:submissions) submission.put("answers",answers.getOrDefault(submission.get("id"),Map.of()));
        return submissions;
    }
    // 【后端】功能模块 · 在线问诊会话功能实现
    // 【后端】【在线问诊】汇总会话及消息，附上当前角色可见的候诊信息。
    // 【后端】【问诊复核】医生可看自己的问诊、本人复核的记录，以及尚未分配的接诊和复核任务。
    private static final String DOCTOR_CONSULTATIONS = """
        WHERE c.doctor_id=? OR c.closure_reviewer_id=? OR
        (c.doctor_id IS NULL AND (c.status='待接诊' OR
         (c.status='已结束' AND c.student_ended_at IS NOT NULL AND c.closure_reviewer_id IS NULL)))
        """;
    // 【后端】【问诊管理】管理端读取对话、病历摘要和学生主动结束后的复核结果。
    public List<Map<String,Object>> consultations(Actor actor,String where,Object...args){
        var consultations=rows("SELECT c.id,c.student_id AS studentId,c.doctor_id AS doctorId,c.exam_appointment_id AS examAppointmentId,c.subject,c.description,c.status,c.created_at AS createdAt,c.version,c.is_simulated AS isSimulated,c.ai_enabled AS aiEnabled,c.student_ended_at AS studentEndedAt,c.closure_reviewer_id AS closureReviewerId,c.closure_reviewed_at AS closureReviewedAt,c.closure_decision AS closureDecision,c.closure_note AS closureNote,n.summary FROM consultations c LEFT JOIN clinical_notes n ON n.consultation_id=c.id "+where+" ORDER BY c.created_at DESC,c.id DESC",args);
        if(consultations.isEmpty()) return consultations;
        String scope = where.isBlank() ? "" : " WHERE consultation_id IN (SELECT c.id FROM consultations c "+where+")";
        var messages=rows("SELECT id,consultation_id,sender_id,sender_role,content,sent_at,ai_provider,ai_model FROM consultation_messages"+scope+" ORDER BY id",args);
        var runs=rows("SELECT consultation_id,source_message_id,status,doctor_brief,error_message,updated_at,attempts FROM consultation_ai_runs"+scope+" ORDER BY source_message_id DESC",args);
        for(var c:consultations){
            // 候诊列表不暴露报告关联，接诊后由负责医生在已有档案权限内查阅。
            if(actor.role().equals("doctor")&&!actor.id().equals(str(c,"doctorId")))c.remove("examAppointmentId");
            c.put("messages",messages.stream().filter(m->Objects.equals(m.get("consultation_id"),c.get("id"))).map(m->map("id",m.get("id"),"sender",switch(str(m,"sender_role")){case "doctor"->"医生";case "ai"->"AI助手";default->"学生";},"senderId",m.get("sender_id"),"content",m.get("content"),"at",m.get("sent_at"),"provider",m.get("ai_provider"),"model",m.get("ai_model"))).toList());
            var run=runs.stream().filter(r->Objects.equals(r.get("consultation_id"),c.get("id"))).findFirst().orElse(null);
            c.put("assistant",map("enabled",c.get("aiEnabled"),"doctorOnline",presence.online(str(c,"doctorId")),"status",run==null?"idle":run.get("status"),"error",run==null?"":run.get("error_message"),"updatedAt",run==null?"":run.get("updated_at"),"sourceMessageId",run==null?null:run.get("source_message_id"),"attempts",run==null?0:run.get("attempts")));
            // 【后端】【AI 交接摘要】取最近一次含摘要的候诊记录，学生响应中不返回医生交接内容。
            var brief=runs.stream().filter(r->Objects.equals(r.get("consultation_id"),c.get("id"))&&!str(r,"doctor_brief").isBlank()).findFirst().orElse(null);
            if(!actor.role().equals("student") && brief!=null)c.put("aiBrief",map("text",brief.get("doctor_brief"),"at",brief.get("updated_at"),"sourceMessageId",brief.get("source_message_id"),"example",str(brief,"status").equals("example")));
        }return consultations;
    }
    // 【后端】【体检排班】将机构、检查类型、时段和组员合并成预约目录，附上医生可用状态。
    private Map<String,Object> clinicDirectory(java.time.LocalDateTime serverNow){
        var result = new LinkedHashMap<String,Object>();
        // 【后端】 【校医院科室】目录同时返回服务用途和启用状态，用于区分校内科室与院外协作机构。
        result.put("hospitals",rows("SELECT id,name,address,phone,hours,enabled,version,service_kind AS kind,description FROM hospitals ORDER BY id"));
        // 【后端】功能模块 · 体检项目与医生排班查询功能实现
        // 【后端】 【体检类型】加载体检项目目录及预约所需的信息。
        var examTypes=rows("SELECT id,name,description,duration,preparation,service_flow AS serviceFlow,enabled,version FROM exam_types ORDER BY id");
        result.put("examTypes",examTypes);
        var schedules=rows("SELECT id,team_name AS teamName,hospital_id AS hospitalId,type_id AS typeId,exam_date AS date,start_time AS start,end_time AS end,capacity,reserved,status,doctor_id AS doctorId,checkin_location AS checkinLocation,notes,version FROM exam_schedules ORDER BY exam_date,start_time,id");
        var members=ExamTeam.members(db,"").stream().collect(java.util.stream.Collectors.groupingBy(m->str(m,"scheduleId")));
        for(var s:schedules){
            String name=str(s,"teamName");
            s.remove("teamName");
            s.put("team",name.isEmpty()?null:map("name",name,"members",members.getOrDefault(str(s,"id"),List.of())));
        }
        result.put("schedules",schedules);
        // 【后端】 【找医生】将医生在岗地点、时段和开放排班汇入 doctorAvailability。
        result.put("doctorAvailability",attendance.directory(schedules,examTypes,serverNow));
        return result;
    }

    // 【后端】【工作台】只有所有学生都能看到的目录与已发布问卷可以共用，个人信息始终单独读取。
    record StudentCatalog(java.time.LocalDateTime time,Map<String,Object> directory,List<Map<String,Object>> published,
                          List<PosterService.Banner> banners) {}
    // 【后端】【健康首页】学生间共享的目录只含公共内容，预约、问诊和个人资料由 workspace 分别装配。
    @Transactional(readOnly=true)
    public StudentCatalog studentCatalog(){
        var time=java.time.LocalDateTime.now(ZONE);
        return new StudentCatalog(time,clinicDirectory(time),surveys("WHERE status='已发布'"),posters.banners(false));
    }

    // 【后端】【工作台】读取服务端时间和角色范围，再按业务依次装配响应。
    @Transactional(readOnly=true)
    // 【后端】 【数据与备份】管理员的 JSON 导出复用 workspace 的业务数据，数据库备份另由 server-tools.mjs 处理。
    // 【后端】 【工作台】按本次登录角色汇总可见工作台内容。
    public Map<String,Object> workspace(Actor actor,StudentCatalog catalog){
        // 【后端】【管理概览】管理员读取全校业务数据，学生、医生使用各自的数据范围。
        var result=new LinkedHashMap<String,Object>();boolean admin=actor.role().equals("admin"),student=actor.role().equals("student");
        var serverNow=student?catalog.time():java.time.LocalDateTime.now(ZONE);
        // 【后端】 【健康首页】合并公共目录和本次登录学生的个人资料，首页待办由 StudentOverview 汇总。
        result.putAll(student?catalog.directory():clinicDirectory(serverNow));
        var allowed=authorizedStudents(actor);
        var user=profileRow(actor.id(),student,student);
        result.put("profile",profileView(actor.id(),student,user));
        // 医生与管理员按原有授权范围查询，不能用当前账号本人的记录判断整个队列。
        java.util.function.Predicate<String> load = key -> !student || bool(user.get(key));
        // 【后端】【健康画像】提供学生最近的健康跟进记录，供前端 RiskAssessment.vue 计算画像状态。
        result.put("healthFollowups",student && load.test("hasFollowups")?rows("SELECT id,trend,note,DATE_FORMAT(created_at,'%Y-%m-%d %H:%i') AS createdAt FROM health_followups WHERE student_id=? ORDER BY created_at DESC,id DESC LIMIT 12",actor.id()):List.of());
        var visibleUsers=admin?users("ORDER BY role,id"):student?users("WHERE id=? OR (role='doctor' AND enabled=TRUE)",actor.id()):users("WHERE id=? OR (role='doctor' AND enabled=TRUE) OR id IN (SELECT c.student_id FROM consultations c " + DOCTOR_CONSULTATIONS + ") OR id IN (SELECT student_id FROM questionnaire_submissions WHERE reviewer_id=?) OR id IN (SELECT a.student_id FROM appointments a JOIN exam_schedules s ON s.id=a.schedule_id WHERE s.hospital_id=? AND (s.doctor_id=? OR s.doctor_id IS NULL))",actor.id(),actor.id(),actor.id(),actor.id(),actor.hospitalId(),actor.id());
        if(admin)result.put("examItems",ExamMeasurements.ITEMS);
        // 跨科室组员只在到场后看到分项任务及学生姓名，不由此获得学生完整档案权限。
        if(actor.role().equals("doctor")){
            var known=new HashSet<>(visibleUsers.stream().map(u->str(u,"id")).toList());
            for(var u:rows("""
                SELECT DISTINCT u.id,u.name,'学生' AS role FROM sys_users u JOIN appointments a ON a.student_id=u.id
                JOIN exam_schedule_members m ON m.schedule_id=a.schedule_id
                WHERE m.doctor_id=? AND a.arrived_at IS NOT NULL AND a.status='已确认' AND a.is_simulated=FALSE
                """,actor.id()))if(known.add(str(u,"id")))visibleUsers.add(u);
        }
        result.put("users",visibleUsers);
        // 【后端】【医生工作台】读取当前医生在线接诊状态和签到班次，供工作台展示。
        result.put("doctorPresence",actor.role().equals("doctor")?presence.view(actor.id()):null);
        // 【后端】 【医生签到】向当前医生返回自己的班次与历史签到。
        result.put("doctorAttendance",attendance.mine(actor));
        // 【后端】 【医生工作台】按科室与排班责任人筛选体检任务，接诊队列使用下方问诊范围。
        String appointmentScope=admin?"":student?" WHERE student_id=?":" WHERE schedule_id IN (SELECT id FROM exam_schedules WHERE hospital_id=? AND (doctor_id=? OR doctor_id IS NULL))"
                +" OR (arrived_at IS NOT NULL AND status='已确认' AND is_simulated=FALSE AND schedule_id IN (SELECT schedule_id FROM exam_schedule_members WHERE doctor_id=?))";
        String notice=student?"student_notice_at":admin?"NULL":"IF((SELECT doctor_id FROM exam_schedules WHERE id=appointments.schedule_id) IS NOT NULL,doctor_notice_at,NULL)";
        String draftFlag=actor.role().equals("doctor")
                ?"EXISTS(SELECT 1 FROM exam_result_drafts draft WHERE draft.appointment_id=appointments.id AND draft.doctor_id=? AND draft.submitted_at IS NULL) AS hasExamDraft,"
                +"EXISTS(SELECT 1 FROM exam_result_drafts d WHERE d.appointment_id=appointments.id AND d.doctor_id=? AND JSON_CONTAINS_PATH(d.data_json,'one','$.returnReason')) AS needsCorrection,"
                :"";
        // 【后端】【体检预约】同时返回预约进度与草稿标记，供学生详情和医生待办使用。
        // 【后端】【预约管理】管理员可查询全部预约及进度，医生和学生按 appointmentScope 缩小范围。
        result.put("appointments",!load.test("hasAppointments")?List.of():
            rows("SELECT "+draftFlag+"(SELECT JSON_ARRAYAGG(d.doctor_id) FROM exam_result_drafts d WHERE d.appointment_id=appointments.id AND d.submitted_at IS NOT NULL) AS submittedDoctors,id,appointment_number AS appointmentNumber,student_id AS studentId,schedule_id AS scheduleId,status,reason,confirmed_at AS confirmedAt,closed_at AS closedAt,previous_appointment_id AS previousAppointmentId,(SELECT er.created_at FROM exam_results er WHERE er.appointment_id=appointments.id) AS archivedAt,checked_in_at AS checkedInAt,arrived_at AS arrivedAt,arrived_by AS arrivedBy,"+notice+" AS noticeAt,created_at AS createdAt,exam_date AS examDate,guide_snapshot AS guide,is_simulated AS isSimulated,(SELECT er.doctor_id FROM exam_results er WHERE er.appointment_id=appointments.id) AS resultDoctorId,version FROM appointments"+appointmentScope+" ORDER BY created_at DESC,id DESC",admin?new Object[]{}:student?new Object[]{actor.id()}:new Object[]{actor.id(),actor.id(),actor.hospitalId(),actor.id(),actor.id()}));
        // 【后端】 【问诊管理】管理员查看全部会话，学生查本人，医生查负责的会话与可领取的任务。
        result.put("consultations",!load.test("hasConsultations")?List.of():admin?consultations(actor,""):student?consultations(actor,"WHERE c.student_id=?",actor.id()):consultations(actor,DOCTOR_CONSULTATIONS,actor.id(),actor.id()));
        String placeholders=allowed.isEmpty()?"'__none__'":String.join(",",Collections.nCopies(allowed.size(),"?"));
        // 【后端】【我的健康档案】按授权学生集合读取体检报告、问诊及问卷相关的归档记录。
        result.put("records",!load.test("hasRecords")?List.of():
            rows("SELECT h.id,h.student_id AS studentId,h.type,h.title,h.record_date AS date,h.source_id AS sourceId,h.operator_name AS operator,h.summary,h.values_json AS `values`,UNIX_TIMESTAMP(er.created_at) AS reportedAt FROM health_records h LEFT JOIN exam_results er ON h.type='体检结果' AND er.appointment_id=h.source_id WHERE h.student_id IN ("+placeholders+") ORDER BY h.record_date DESC,reportedAt DESC,h.id DESC",allowed.toArray()));
        // 【后端】【问卷审核】医生工作台仅加载分配给自己的答卷，学生只加载本人记录。
        // 【后端】【问卷管理】管理员查阅全部问卷和回收结果，学生与审核医生按各自的范围读取。
        List<Map<String,Object>> answers=!load.test("hasSubmissions")?List.of():admin?submissions(""):submissions(student?"WHERE student_id=?":"WHERE reviewer_id=?",actor.id());
        // 学生填过已下架的问卷时按本人提交记录补齐历史版本，不能把历史问卷带给其他学生。
        if(student){
            boolean needsHistory=answers.stream().anyMatch(a->catalog.published().stream()
                .noneMatch(q->Objects.equals(q.get("id"),a.get("surveyId"))));
            result.put("surveys",needsHistory?surveys("WHERE status='已发布' OR id IN (SELECT questionnaire_id FROM questionnaire_submissions WHERE student_id=?)",actor.id()):catalog.published());
        }else result.put("surveys",admin?surveys(""):surveys("WHERE reviewer_id=? OR id IN (SELECT questionnaire_id FROM questionnaire_submissions WHERE reviewer_id=?)",actor.id(),actor.id()));
        result.put("submissions",answers);
        // 【后端】【健康评估】评估记录带有提交时的规则与维度数据，供历史对照。
        // 【后端】【评级与风险记录】加载已保存的分值、等级、规则与来源快照，管理员可追溯原始问卷。
        // 【后端】【评级与风险提示】同一查询按授权学生范围返回评估历史，学生只能查看本人数据。
        result.put("assessments",!load.test("hasAssessments")?List.of():
            rows("SELECT a.id,a.student_id AS studentId,a.submission_id AS submissionId,a.assessed_on AS date,a.score,a.level,a.rule_name AS rule,a.explanation,a.status,a.rule_snapshot AS ruleSnapshot,a.input_snapshot AS inputSnapshot,a.question_snapshot AS questionSnapshot,r.advice AS risk,a.dimensions_json AS dimensions,s.is_simulated AS isSimulated,DATE_FORMAT(s.reviewed_at,'%Y-%m-%d %H:%i:%s') AS reviewedAt,s.reviewer_id AS reviewerId,s.survey_snapshot AS surveySnapshot FROM health_assessments a JOIN questionnaire_submissions s ON s.id=a.submission_id LEFT JOIN risk_predictions r ON r.assessment_id=a.id WHERE a.student_id IN ("+placeholders+") ORDER BY a.assessed_on DESC,s.reviewed_at DESC,a.id DESC",allowed.toArray()));
        // 仅下发各自队列。病史、测量依据与随访正文需在详情接口单独校验权限。
        // 【后端】 【病情预测管理】管理员查看全校任务，医生只看本人负责的任务，学生仅看自己的提示。
        String riskScope=admin?"":student?" WHERE r.student_id=?":" WHERE r.doctor_id=?";
        // 【后端】 【健康随访】下发任务状态与随访日期，供页面筛选待办和逾期任务。
        result.put("riskReviews",!load.test("hasRiskReviews")?List.of():rows("""
            SELECT r.id,r.student_id AS studentId,s.name AS studentName,r.doctor_id AS doctorId,d.name AS doctorName,
                   r.trigger_name AS triggerName,r.status,r.version,r.due_on AS dueOn,r.assessment_id AS assessmentId,
                   r.appointment_id AS appointmentId,r.created_at AS createdAt,r.updated_at AS updatedAt,
                   IF(? AND r.status='待复核',NULL,r.alert_count) AS alertCount,
                   ar.name AS ruleName,ar.version AS ruleVersion
            FROM risk_reviews r JOIN sys_users s ON s.id=r.student_id JOIN sys_users d ON d.id=r.doctor_id
            JOIN assessment_rules ar ON ar.id=r.rule_id
            """+riskScope+" ORDER BY r.updated_at DESC,r.id DESC",admin?new Object[]{false}:new Object[]{student,actor.id()}));
        // 【后端】【院外转诊】将转诊记录与来源问诊关联，供学生和医生回看。
        result.put("referrals",!load.test("hasReferrals")?List.of():
            rows("SELECT id,student_id AS studentId,doctor_id AS doctorId,source_type AS sourceType,source_id AS sourceId,hospital_id AS hospitalId,reason,instructions,hospital_snapshot AS hospitalSnapshot,created_at AS createdAt,is_simulated AS isSimulated FROM referrals"+(admin?"":student?" WHERE student_id=?":" WHERE doctor_id=?")+" ORDER BY created_at DESC,id DESC",admin?new Object[]{}:new Object[]{actor.id()}));
        // 【后端】 【评估规则】读取规则版本、适用条件与复核说明，已生成的记录另存当时的快照。
        result.put("rules",admin||!student?rows("SELECT id,series_code AS seriesCode,name,type,version,enabled,description,scoring_method AS scoringMethod,applies_to AS appliesTo,source_note AS sourceNote,review_steps AS reviewSteps,revision_note AS revisionNote FROM assessment_rules ORDER BY version DESC,id"):List.of());
        // 【后端】【活动与海报】学生首页按答卷状态过滤活动，管理员另可读取登录页海报。
        result.put("banners",student?PosterService.forStudent(catalog.banners(),answers):
            posters.banners(admin).stream().map(PosterService.Banner::view).toList());
        if(admin)result.put("loginBanners",posters.loginList(true));
        // 【后端】功能模块 · 系统管理与操作日志功能完善
        // 【后端】 【操作日志】管理员查看最近的操作记录，并用 AuditDetails 补充可读的业务说明。
        if(admin){
            var logs=rows("SELECT id,operator_name AS operator,action,target,detail,result,occurred_at AS at FROM operation_logs ORDER BY id DESC LIMIT 1000");
            AuditDetails.describe(logs,result);
            result.put("logs",logs);
        }else result.put("logs",List.of());
        result.put("authorizedStudentIds",allowed);result.put("serverDate",serverNow.toLocalDate().toString());result.put("serverTime",serverNow.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));result.put("currentUser",actor.view());return result;
    }
}
