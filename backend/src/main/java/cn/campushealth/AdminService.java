// 【后端】【后台管理】按资源类型保存人员、机构、体检项目、排班、规则及海报，更新时核对版本。
package cn.campushealth;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

@Service
public class AdminService {
    final Database db;final AuthService auth;final AppointmentService appointments;final PosterService posters;
    private final LoginBannerCache loginCache;
    private final TransactionTemplate defaultWrite, scheduleWrite;
    public AdminService(Database db,AuthService auth,AppointmentService appointments,PosterService posters,PlatformTransactionManager transactions, LoginBannerCache loginCache){
        this.loginCache=loginCache;
        this.db=db;this.auth=auth;this.appointments=appointments;this.posters=posters;
        defaultWrite=new TransactionTemplate(transactions);
        scheduleWrite=new TransactionTemplate(transactions);
        scheduleWrite.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }
    String auditKind(String kind){return kind.equals("login-banners")?"登录页海报":kind;}
    String table(String kind){return switch(kind){case "users"->"sys_users";case "hospitals"->"hospitals";case "types"->"exam_types";case "schedules"->"exam_schedules";case "rules"->"assessment_rules";case "banners"->"homepage_banners";case "login-banners"->"login_banners";default->throw new ApiException(404,"管理分类不存在。");};}
    void activeHospital(String id,String kind){
        var row=db.optional("SELECT service_kind,enabled FROM hospitals WHERE id=? FOR UPDATE",id);
        require(row!=null && kind.equals(str(row,"service_kind")) && bool(row.get("enabled")),
            kind.equals("external")?"请选择启用的院外协作机构。":"请选择启用的校内接诊科室。");
    }
    void protectAffiliations(String id,String previousKind,String kind,boolean enabled){
        if(!enabled || !kind.equals("external"))
            conflict(db.count("SELECT COUNT(*) FROM sys_users WHERE external_hospital_id=?",id)==0,"此机构仍关联外聘医生，请先在医生管理中调整或解除关联。");
        if(!previousKind.equals(kind) || (!enabled && previousKind.equals("external")))
            conflict(db.count("SELECT COUNT(*) FROM sys_users WHERE role='doctor' AND hospital_id=?",id)==0,"此机构仍关联医生，请先为相关医生调整接诊科室。");
    }
    // 【后端】 【医生管理】停用或调科前检查医生名下未完成的风险复核与随访任务。
    void protectDoctor(String id){
        conflict(db.count("SELECT COUNT(*) FROM risk_reviews WHERE doctor_id=? AND status<>'已完成'",id)==0,
            "该医生有未完成的风险复核或随访，请先完成或转交。");
        conflict(db.count("SELECT COUNT(*) FROM exam_schedules s WHERE (s.doctor_id=? OR EXISTS (SELECT 1 FROM exam_schedule_members m WHERE m.schedule_id=s.id AND m.doctor_id=?)) AND ((s.status='开放' AND s.exam_date>=?) OR EXISTS (SELECT 1 FROM appointments a WHERE a.schedule_id=s.id AND a.status IN ('待确认','已确认')))",id,id,today().toString())==0,"该医生仍有开放排班或未完成预约，请先处理排班和预约。");}
    void protectAdmin(Actor actor,Map<String,Object> prior,boolean enabled){if(prior!=null&&str(prior,"role").equals("admin")&&bool(prior.get("enabled"))&&!enabled){require(!actor.id().equals(str(prior,"id")),"不能停用当前登录的管理员。");require(db.count("SELECT COUNT(*) FROM sys_users WHERE role='admin' AND enabled=TRUE")>1,"至少保留一个启用的管理员。");}}
    public Object save(Actor actor,String kind,String requestedId,Map<String,Object> request){
        var write="schedules".equals(kind)?scheduleWrite:defaultWrite;
        return write.execute(status->saveResource(actor,kind,requestedId,request));
    }
    private Object saveResource(Actor actor,String kind,String requestedId,Map<String,Object> request){
        actor.require("admin");String table=table(kind),id=requestedId==null?id(kind.toUpperCase().substring(0,Math.min(2,kind.length()))):requestedId;
        Map<String,Object> prior=requestedId==null?null:db.one("SELECT * FROM "+table+" WHERE id=? FOR UPDATE",id);var values=new LinkedHashMap<String,Object>();boolean enabled=bool(request.get("enabled"));
        boolean versioned=Set.of("users","hospitals","types","schedules","banners","login-banners").contains(kind);
        if(prior!=null&&versioned)appointments.version(prior,request);
        ExamTeam changedTeam=null;
        switch(kind){
            // 【后端】【账号权限】账号分配同时核对角色与任职机构，避免变更后原业务失去负责人。
            // 【后端】【人员与账号】管理员通过 users 维护学生、医生和管理员。已有账号保留原角色。
            case "users"->{
                String name=text(request,"name",80),username=text(request,"number",64),label=text(request,"role",16),role=switch(label){case "学生"->"student";case "医生"->"doctor";case "管理员"->"admin";default->throw new ApiException(400,"账号角色无效。");};
                require(username.matches("[A-Za-z0-9_@.\\-]{3,64}"),"账号只支持 3–64 位字母、数字及 _ @ . -。");require(prior==null||str(prior,"role").equals(role),"已有账号不能直接更改业务角色。");protectAdmin(actor,prior,enabled);
                // 【后端】【医生管理】新增或编辑医生时校验校内接诊科室，外聘来源需另选有效的院外机构。
                String hospital=role.equals("doctor")?text(request,"hospitalId",48):null;
                if(prior!=null&&str(prior,"role").equals("doctor")&&(!enabled||!Objects.equals(hospital,prior.get("hospital_id"))))protectDoctor(id);
                if(hospital!=null)activeHospital(hospital,"campus");
                String external=request.containsKey("externalHospitalId")?str(request,"externalHospitalId").trim():prior==null?"":str(prior,"external_hospital_id");
                if(!external.isEmpty()){
                    require(role.equals("doctor"),"仅医生账号可以关联院外机构。");
                    activeHospital(external,"external");
                }
                values.put("external_hospital_id",external.isEmpty()?null:external);
                if(prior!=null&&Set.of("pending","rejected").contains(str(prior,"registration_status")))require(!enabled,"历史申请不能启用，请由管理员新建账号。");
                values.putAll(map("name",name,"username",username,"role",role,"department",text(request,"department",160),"phone",text(request,"phone",40),"hospital_id",hospital,"enabled",enabled));
                if(prior==null){String password=text(request,"initialPassword",72);auth.passwordPolicy(password);values.put("password_hash",auth.hashPassword(password));values.put("must_change_password",true);}
            }
            // 【后端】【科室管理】维护服务机构与体检项目，排班引用这里的机构和项目编号。
            // 【后端】【校医院科室】校内科室和院外机构在 hospitals 中分开标记用途，变更前核对关联账号。
            case "hospitals"->{String kindValue=str(request,"kind");if(kindValue.isEmpty())kindValue=prior==null?"campus":str(prior,"service_kind");require(Set.of("campus","external").contains(kindValue),"服务机构类型无效。");if(prior!=null)protectAffiliations(id,str(prior,"service_kind"),kindValue,enabled);values.put("service_kind",kindValue);values.put("description",str(request,"description"));require(str(request,"description").length()<=1000,"服务说明过长。");values.putAll(map("name",text(request,"name",120),"address",text(request,"address",240),"phone",text(request,"phone",40),"hours",text(request,"hours",160),"enabled",enabled));}
            // 【后端】【体检类型】校验体检项目名称、项目说明和预计时长，供排班引用。
            // 【后端】【体检项目】体检项目的名称、说明和时长保存在 exam_types，具体时段由排班管理。
            case "types"->values.putAll(map("name",text(request,"name",100),"description",text(request,"description",1000),"duration",integer(request,"duration",5,300),"preparation",text(request,"preparation",1000),"service_flow",text(request.containsKey("serviceFlow")?request:map("serviceFlow",prior==null?"提交预约并等待确认\n按预约时间到报到地点核验身份\n按照现场指引完成检查\n医生审核归档后，在健康档案查看结果":prior.get("service_flow")),"serviceFlow",2000),"enabled",enabled));
            // 【后端】【体检排班】解析分工和开放状态，核对已有预约、名额及每位参与医生的时间冲突。
            case "schedules"->{
                String hospital=text(request,"hospitalId",48),type=text(request,"typeId",48);boolean opening=str(request,"status").equals("开放");require(db.count("SELECT COUNT(*) FROM hospitals WHERE id=?"+(opening?" AND enabled=TRUE":""),hospital)==1,"请选择有效的医院，开放排班需启用医院。");require(db.count("SELECT COUNT(*) FROM exam_types WHERE id=?"+(opening?" AND enabled=TRUE":""),type)==1,"请选择有效的体检类型，开放排班需启用该类型。");
                if(opening)require(db.count("SELECT COUNT(*) FROM hospitals WHERE id=? AND service_kind='campus'",hospital)==1,"院外机构不开放直接预约，请由医生检查后填写转诊建议。");
                String doctor=str(request,"doctorId"),location=str(request,"checkinLocation"),notes=str(request,"notes");require(location.length()<=240&&notes.length()<=1000,"报到地点或补充说明过长。");
                var previousTeam=prior==null?null:ExamTeam.snapshot(db,id,str(prior,"team_name"));
                var team=ExamTeam.parse(db,request.getOrDefault("team",previousTeam),doctor);
                var original=ExamTeam.parse(db,previousTeam,prior==null?"":str(prior,"doctor_id"));
                if(!team.equals(original))changedTeam=team;
                values.put("team_name",team.name());
                if(opening||changedTeam!=null||team.name().isEmpty())team.validateDoctors(db,doctor,hospital,opening,prior);
                require(!str(request,"status").equals("开放")||!doctor.isEmpty(),"开放排班前请分配负责医生。");
                String start=text(request,"start",5),end=text(request,"end",5),status=text(request,"status",16);LocalTime from=LocalTime.parse(start),to=LocalTime.parse(end);require(from.isBefore(to),"结束时间必须晚于开始时间。");require(Set.of("开放","关闭").contains(status),"排班状态无效。");LocalDate date=LocalDate.parse(text(request,"date",10));require(!status.equals("开放")||!date.isBefore(today()),"不能开放过去日期的排班。");int capacity=integer(request,"capacity",1,500),reserved=prior==null?0:((Number)prior.get("reserved")).intValue();require(capacity>=reserved,"总名额不能低于已占名额。");
                if(prior!=null&&db.count("SELECT COUNT(*) FROM appointments WHERE schedule_id=?",id)>0)require(changedTeam==null&&hospital.equals(str(prior,"hospital_id"))&&type.equals(str(prior,"type_id"))&&date.toString().equals(str(prior,"exam_date"))&&start.equals(str(prior,"start_time"))&&end.equals(str(prior,"end_time"))&&doctor.equals(str(prior,"doctor_id"))&&location.equals(str(prior,"checkin_location"))&&notes.equals(str(prior,"notes")),"已有预约的排班只能调整容量或关闭，医生、组内分工、地点和时间等安排请另建新排班。");
                // validateDoctors 已按编号锁住每位参与医生。READ_COMMITTED 让等待者看到前一笔提交，
                // 无需再锁整段日期索引。首尾相接允许，关闭但仍有待办预约的时段也占用医生。
                if(opening)for(String participant:team.name().isEmpty()?List.of(doctor):team.assignments().keySet()){
                    var overlap=db.optional("""
                        SELECT s.start_time,s.end_time FROM exam_schedules s
                        WHERE (s.doctor_id=? OR EXISTS (SELECT 1 FROM exam_schedule_members m WHERE m.schedule_id=s.id AND m.doctor_id=?)) AND s.exam_date=? AND s.id<>?
                          AND s.start_time<? AND s.end_time>?
                          AND (s.status='开放' OR EXISTS (
                              SELECT 1 FROM appointments a WHERE a.schedule_id=s.id AND a.status IN ('待确认','已确认')
                          ))
                        ORDER BY s.start_time LIMIT 1
                        """,participant,participant,date,id,end,start);
                    if(overlap!=null) throw new ApiException(409,"医生排班时间冲突，"+db.one("SELECT name FROM sys_users WHERE id=?",participant).get("name")+" "+date+" "+overlap.get("start_time")+"–"+overlap.get("end_time")+" 已有安排，请调整时间或更换医生。");
                }
                values.putAll(map("hospital_id",hospital,"type_id",type,"exam_date",date.toString(),"start_time",start,"end_time",end,"capacity",capacity,"reserved",reserved,"status",status,"doctor_id",doctor.isEmpty()?null:doctor,"checkin_location",location,"notes",notes));
            }
            // 【后端】【健康评估】维护评级与风险提示规则，已创建的系列不能跨类型修改。
            // 【后端】【评估规则】保存评级或风险提示规则时核对系列、版本及适用范围。
            case "rules"->{
                String type=text(request,"type",40);
                require(Set.of("评级规则","风险提示").contains(type),"规则类型无效。");
                require(prior==null||type.equals(str(prior,"type")),"同系列规则的类型不能改变。");
                String method=str(request,"scoringMethod");
                require(Set.of("","none","option-index-v1").contains(method),"不支持此计分方式。");
                require(type.equals("评级规则")||!method.equals("option-index-v1"),"风险提示不能设置评分算法。");
                String series=prior==null?id:str(prior,"series_code");
                int version=prior==null?1:((Number)db.one("SELECT MAX(version) AS n FROM assessment_rules WHERE series_code=?",series).get("n")).intValue()+1;
                values.putAll(map("series_code",series,"name",text(request,"name",160),"type",type,
                    "version",version,"enabled",enabled,"description",text(request,"description",2000),
                    "scoring_method",method.equals("option-index-v1")?method:null,
                    "applies_to",text(request,"appliesTo",300),"source_note",text(request,"sourceNote",500),
                    "review_steps",text(request,"reviewSteps",1000),"revision_note",text(request,"revisionNote",300)));
                if(prior!=null){id=id("R");prior=null;}
                // 未启用的新版本不替换当前规则。
                if(enabled)db.update("UPDATE assessment_rules SET enabled=FALSE WHERE type=?",type);
            }
            // 【后端】【活动海报】区分工作台活动和登录轮播的保存规则。
            // 【后端】 【活动与海报】工作台活动由 PosterService.values 校验，登录页轮播由 loginValues 校验。
            case "banners"->values.putAll(posters.values(request));
            // 【后端】【登录页海报】登录页使用独立的 login-banners 资源，避免与学生首页活动混用。
            case "login-banners"->values.putAll(posters.loginValues(request));
        }
        if(prior==null){values.put("id",id);db.insert(table,values);if(kind.equals("users")&&str(values,"role").equals("student"))db.insert("student_profiles",map("user_id",id));}
        else{if(versioned)values.put("version",((Number)prior.get("version")).intValue()+1);db.edit(table,id,values);}
        if(changedTeam!=null)changedTeam.store(db,id);
        if(kind.equals("users")&&!enabled)db.update("DELETE FROM auth_sessions WHERE user_id=?",id);
        if ("login-banners".equals(kind)) loginCache.changedAfterCommit();
        auth.audit(actor,(requestedId==null?"新增":"更新")+auditKind(kind),id,AuditDetails.adminChange(kind,values,prior));
        return Map.of("id",id);
    }
    // 【后端】 【人员与账号】停用账号时检查管理员和医生承担的业务，随后注销该用户的现有会话。
    @Transactional public void toggle(Actor actor,String kind,String id,Map<String,Object> request){actor.require("admin");require(!kind.equals("schedules"),"请编辑排班的开放状态。");String table=table(kind);var row=db.one("SELECT * FROM "+table+" WHERE id=? FOR UPDATE",id);boolean enabled=bool(request.get("enabled"));boolean versioned=Set.of("users","hospitals","types","banners","login-banners").contains(kind);if(kind.equals("users")&&Set.of("pending","rejected").contains(str(row,"registration_status")))require(!enabled,"历史申请不能启用，请由管理员新建账号。");require(request.get("enabled") instanceof Boolean,"请指定启用状态。");if(versioned)appointments.version(row,request);
        if(kind.equals("hospitals")&&!enabled)protectAffiliations(id,str(row,"service_kind"),str(row,"service_kind"),false);
        if(kind.equals("users")){protectAdmin(actor,row,enabled);if(!enabled&&str(row,"role").equals("doctor"))protectDoctor(id);if(!enabled)db.update("DELETE FROM auth_sessions WHERE user_id=?",id);}if(kind.equals("rules")&&enabled)db.update("UPDATE assessment_rules SET enabled=FALSE WHERE type=?",row.get("type"));db.update("UPDATE "+table+" SET enabled=?"+(versioned?",version=version+1":"")+" WHERE id=?",enabled,id);
        row.put("enabled",enabled);
        if ("login-banners".equals(kind)) loginCache.changedAfterCommit();
        auth.audit(actor,(enabled?"启用":"停用")+auditKind(kind),id,AuditDetails.adminChange(kind,row,null));
    }
    // 【后端】功能模块 · 用户信息管理与账号分配
    // 【后端】【重置密码】管理员为指定账号更新初始密码，要求用户下次登录时修改。
    @Transactional public void resetPassword(Actor actor,String id,Map<String,Object> request){actor.require("admin");String password=text(request,"password",72);auth.passwordPolicy(password);var account=db.one("SELECT name FROM sys_users WHERE id=? FOR UPDATE",id);require(!actor.id().equals(id),"请通过修改密码入口修改自己的密码。");db.update("UPDATE sys_users SET password_hash=?,must_change_password=TRUE,version=version+1 WHERE id=?",auth.hashPassword(password),id);db.update("DELETE FROM auth_sessions WHERE user_id=?",id);auth.audit(actor,"重置账号密码",id,"重置「"+str(account,"name")+"」的登录密码，下次登录须修改");}
    // 【后端】【个人资料】独立更新性别时保留其余健康信息，完整资料更新见 profile。
    private static String profileGender(Map<String,Object> request){
        String gender=text(request,"gender",16);
        require(Set.of("男","女","未填写","其他").contains(gender),"性别选项无效。");
        return gender;
    }

    // 单独保存性别，避免同时提交仍在编辑的联系方式和健康背景。
    @Transactional public String saveProfileGender(Actor actor,Map<String,Object> request){
        actor.require("student");
        require(request.keySet().equals(Set.of("gender")),"仅可提交性别选项。");
        String gender=profileGender(request);
        db.update("INSERT INTO student_profiles (user_id,gender) VALUES (?,?) ON DUPLICATE KEY UPDATE gender=?",
            actor.id(),gender,gender);
        auth.audit(actor,"修改个人资料",actor.id(),"更新个人资料中的性别");
        return gender;
    }

    @Transactional public void profile(Actor actor,Map<String,Object> request){
        actor.require("student");String name=text(request,"name",80),phone=text(request,"phone",40),gender=profileGender(request),birth=str(request,"birth"),allergy=str(request,"allergy"),emergency=str(request,"emergency"),medicalHistory=str(request,"medicalHistory"),currentConcern=str(request,"currentConcern");require(birth.isEmpty()||!LocalDate.parse(birth).isAfter(today()),"出生日期不能晚于今天。");require(phone.equals("未填写")||phone.matches("[0-9*+\\-\\s]{7,20}"),"联系电话格式不正确。");require(allergy.length()<=500&&emergency.length()<=160&&medicalHistory.length()<=2000&&currentConcern.length()<=1000,"资料字段过长。");db.update("UPDATE sys_users SET name=?,phone=?,version=version+1 WHERE id=?",name,phone,actor.id());db.update("UPDATE student_profiles SET gender=?,birth=?,allergy=?,emergency=?,medical_history=?,current_concern=?,share_risk_history=? WHERE user_id=?",gender,birth,allergy,emergency,medicalHistory,currentConcern,Boolean.TRUE.equals(request.get("shareRiskHistory")),actor.id());auth.audit(actor,"修改个人资料",actor.id());
    }
}
