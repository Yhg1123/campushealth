// 【后端】【业务接口】学生、医生和管理端共用的业务路由，按下方标签查找对应服务。
package cn.campushealth;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class BusinessController {
    final WorkspaceService views;final AppointmentService appointments;final ConsultationService consultations;final SurveyService surveys;final AdminService admin;final ReferralService referrals;final HealthFollowupService healthFollowups;
    public BusinessController(WorkspaceService views,AppointmentService appointments,ConsultationService consultations,SurveyService surveys,AdminService admin,ReferralService referrals,HealthFollowupService healthFollowups){this.views=views;this.appointments=appointments;this.consultations=consultations;this.surveys=surveys;this.admin=admin;this.referrals=referrals;this.healthFollowups=healthFollowups;}
    static Object ok(){return Map.of("message","操作成功。");}
    // 【后端】【工作台】GET /api/workspace 汇总当前角色可见的业务数据。
    private final ConcurrentRead<WorkspaceService.StudentCatalog> studentCatalog=new ConcurrentRead<>();
    @GetMapping("/workspace") public Object workspace(@RequestAttribute Actor actor){
        if("student".equals(actor.role())){
            // 先合并同时到达的公共查询，避免等待目录的请求占满数据库连接。
            var catalog=studentCatalog.read(()->{
                appointments.expireDue();
                return views.studentCatalog();
            });
            return views.workspace(actor,catalog);
        }
        appointments.expireDue();
        return views.workspace(actor,null);
    }
    @GetMapping("/admin/export") public Object export(@RequestAttribute Actor actor){actor.require("admin");return Map.of("format","campus-health-database-export","version",2,"exportedAt",java.time.Instant.now().toString(),"data",views.workspace(actor,null));}
    // 【后端】【健康档案】区分管理员查看学生资料与按学生编号查阅健康记录。
    @GetMapping("/admin/students/{studentId}/profile") public Object studentProfile(@RequestAttribute Actor actor,@PathVariable String studentId){actor.require("admin");views.requireStudentAccess(actor,studentId);return views.profile(studentId,false);}
    // 【后端】功能模块 · 问诊与健康档案模块基础开发
    @GetMapping("/health-records/{studentId}") public Object records(@RequestAttribute Actor actor,@PathVariable String studentId){views.requireStudentAccess(actor,studentId);return views.rows("SELECT id,type,title,record_date AS date,source_id AS sourceId,operator_name AS operator,summary,values_json AS `values` FROM health_records WHERE student_id=? ORDER BY record_date DESC",studentId);}
    // 【后端】功能模块 · 用户信息管理与账号分配
    @PutMapping("/profile") public Object profile(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){admin.profile(actor,body);return ok();}
    @PutMapping("/profile/gender")
    public Object profileGender(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){
        return Map.of("gender",admin.saveProfileGender(actor,body));
    }
    // 【后端】【健康跟进】学生新增个人记录，复核任务中的反馈另由 RiskReviewController 处理。
    @PostMapping("/health-followups") public Object healthFollowup(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return healthFollowups.add(actor,body);}
    // 【后端】【体检预约】创建、改期、确认、拒绝、报到和取消均转入 AppointmentService。
    @PostMapping("/appointments") public Object book(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return appointments.book(actor,body);}
    @PostMapping("/appointments/{id}/reschedule") public Object reschedule(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){return appointments.reschedule(actor,id,body);}
    @PostMapping("/appointments/{id}/confirm") public Object confirm(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.confirm(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/reject") public Object reject(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.reject(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/check-in") public Object checkIn(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.checkIn(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/arrive") public Object arrive(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.arrive(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/read") public Object readNotice(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.readNotice(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/cancel") public Object cancel(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.cancel(actor,id,body);return ok();}
    // 【后端】【体检登记】读取和暂存结果，处理分项退回、提交及最终归档。
    @GetMapping("/appointments/{id}/result-draft")
    public Object examDraft(@RequestAttribute Actor actor,@PathVariable String id) {
        return appointments.examDraft(actor,id);
    }
    @PostMapping("/appointments/{id}/result-draft")
    public Object saveExamDraft(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body) {
        return appointments.saveExamDraft(actor,id,body);
    }
    @PostMapping("/appointments/{id}/return-items")
    public Object returnItems(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){
        appointments.returnItems(actor,id,body);
        return ok();
    }
    @PostMapping("/appointments/{id}/submit-items")
    public Object submitItems(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){
        appointments.submitItems(actor,id,body);
        return ok();
    }
    @PostMapping("/appointments/{id}/result") public Object result(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.result(actor,id,body);return ok();}
    // 【后端】【在线问诊】从创建会话到医生关闭问诊，具体规则见 ConsultationService。
    @PostMapping("/consultations") public Object consultation(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return consultations.create(actor,body);}
    @PostMapping("/consultations/{id}/accept") public Object accept(@RequestAttribute Actor actor,@PathVariable String id){consultations.accept(actor,id);return ok();}
    @PostMapping("/consultations/{id}/messages") public Object reply(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){consultations.reply(actor,id,body);return ok();}
    @PostMapping("/consultations/{id}/withdraw") public Object withdraw(@RequestAttribute Actor actor,@PathVariable String id){consultations.withdraw(actor,id);return ok();}
    // 【后端】【问诊复核】学生主动结束与医生复核独立于正式病历归档。
    @PostMapping("/consultations/{id}/student-close") public Object studentClose(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){consultations.studentClose(actor,id,body);return ok();}
    @PostMapping("/consultations/{id}/closure-review") public Object reviewClosure(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){consultations.reviewClosure(actor,id,body);return ok();}
    @PostMapping("/consultations/{id}/close") public Object close(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){consultations.close(actor,id,body);return ok();}
    // 【后端】【健康问卷】管理员发布问卷、学生交卷、医生审核共用 SurveyService。
    @PostMapping("/surveys") public Object survey(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return surveys.save(actor,body);}
    @PostMapping("/surveys/{id}/publish") public Object publish(@RequestAttribute Actor actor,@PathVariable String id){surveys.publish(actor,id);return ok();}
    @PostMapping("/surveys/{id}/close") public Object closeSurvey(@RequestAttribute Actor actor,@PathVariable String id){surveys.close(actor,id);return ok();}
    @PostMapping("/surveys/{id}/submissions") public Object submit(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){return surveys.submit(actor,id,body);}
    @PostMapping("/submissions/{id}/review") public Object review(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){surveys.review(actor,id,body);return ok();}
    // 【后端】【院外转诊】医生根据已归档的问诊创建转诊建议。
    @PostMapping("/referrals") public Object referral(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return referrals.create(actor,body);}
    // 【后端】【体检排班】排班使用 /api/admin/schedules，进入 AdminService 的 schedules 分支。
    @PostMapping("/admin/{kind}") public Object create(@RequestAttribute Actor actor,@PathVariable String kind,@RequestBody Map<String,Object> body){return admin.save(actor,kind,null,body);}
    @PutMapping("/admin/{kind}/{id}") public Object update(@RequestAttribute Actor actor,@PathVariable String kind,@PathVariable String id,@RequestBody Map<String,Object> body){return admin.save(actor,kind,id,body);}
    @PostMapping("/admin/{kind}/{id}/status") public Object toggle(@RequestAttribute Actor actor,@PathVariable String kind,@PathVariable String id,@RequestBody Map<String,Object> body){admin.toggle(actor,kind,id,body);return ok();}
    @PostMapping("/admin/users/{id}/password") public Object resetPassword(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){admin.resetPassword(actor,id,body);return ok();}
}
