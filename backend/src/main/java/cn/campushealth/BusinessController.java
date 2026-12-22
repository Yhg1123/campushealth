package cn.campushealth;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class BusinessController {
    final WorkspaceService views;final AppointmentService appointments;final ConsultationService consultations;final SurveyService surveys;final AdminService admin;final ReferralService referrals;final HealthFollowupService healthFollowups;
    public BusinessController(WorkspaceService views,AppointmentService appointments,ConsultationService consultations,SurveyService surveys,AdminService admin,ReferralService referrals,HealthFollowupService healthFollowups){this.views=views;this.appointments=appointments;this.consultations=consultations;this.surveys=surveys;this.admin=admin;this.referrals=referrals;this.healthFollowups=healthFollowups;}
    static Object ok(){return Map.of("message","操作成功。");}
    @GetMapping("/workspace") public Object workspace(@RequestAttribute Actor actor){appointments.expireDue();return views.workspace(actor);}
    @GetMapping("/admin/export") public Object export(@RequestAttribute Actor actor){actor.require("admin");return Map.of("format","campus-health-database-export","version",2,"exportedAt",java.time.Instant.now().toString(),"data",views.workspace(actor));}
    @GetMapping("/admin/students/{studentId}/profile") public Object studentProfile(@RequestAttribute Actor actor,@PathVariable String studentId){actor.require("admin");views.requireStudentAccess(actor,studentId);return views.profile(studentId,false);}
    // 功能模块 · 问诊与健康档案模块基础开发
    @GetMapping("/health-records/{studentId}") public Object records(@RequestAttribute Actor actor,@PathVariable String studentId){views.requireStudentAccess(actor,studentId);return views.rows("SELECT id,type,title,record_date AS date,source_id AS sourceId,operator_name AS operator,summary,values_json AS `values` FROM health_records WHERE student_id=? ORDER BY record_date DESC",studentId);}
    // 功能模块 · 用户信息管理与账号分配
    @PutMapping("/profile") public Object profile(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){admin.profile(actor,body);return ok();}
    @PutMapping("/profile/gender")
    public Object profileGender(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){
        return Map.of("gender",admin.saveProfileGender(actor,body));
    }
    @PostMapping("/health-followups") public Object healthFollowup(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return healthFollowups.add(actor,body);}
    @PostMapping("/appointments") public Object book(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return appointments.book(actor,body);}
    @PostMapping("/appointments/{id}/reschedule") public Object reschedule(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){return appointments.reschedule(actor,id,body);}
    @PostMapping("/appointments/{id}/confirm") public Object confirm(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.confirm(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/reject") public Object reject(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.reject(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/check-in") public Object checkIn(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.checkIn(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/arrive") public Object arrive(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.arrive(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/read") public Object readNotice(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.readNotice(actor,id,body);return ok();}
    @PostMapping("/appointments/{id}/cancel") public Object cancel(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){appointments.cancel(actor,id,body);return ok();}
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
    @PostMapping("/consultations") public Object consultation(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return consultations.create(actor,body);}
    @PostMapping("/consultations/{id}/accept") public Object accept(@RequestAttribute Actor actor,@PathVariable String id){consultations.accept(actor,id);return ok();}
    @PostMapping("/consultations/{id}/messages") public Object reply(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){consultations.reply(actor,id,body);return ok();}
    @PostMapping("/consultations/{id}/withdraw") public Object withdraw(@RequestAttribute Actor actor,@PathVariable String id){consultations.withdraw(actor,id);return ok();}
    @PostMapping("/consultations/{id}/close") public Object close(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){consultations.close(actor,id,body);return ok();}
    @PostMapping("/surveys") public Object survey(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return surveys.save(actor,body);}
    @PostMapping("/surveys/{id}/publish") public Object publish(@RequestAttribute Actor actor,@PathVariable String id){surveys.publish(actor,id);return ok();}
    @PostMapping("/surveys/{id}/close") public Object closeSurvey(@RequestAttribute Actor actor,@PathVariable String id){surveys.close(actor,id);return ok();}
    @PostMapping("/surveys/{id}/submissions") public Object submit(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){return surveys.submit(actor,id,body);}
    @PostMapping("/submissions/{id}/review") public Object review(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){surveys.review(actor,id,body);return ok();}
    @PostMapping("/referrals") public Object referral(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return referrals.create(actor,body);}
    @PostMapping("/admin/{kind}") public Object create(@RequestAttribute Actor actor,@PathVariable String kind,@RequestBody Map<String,Object> body){return admin.save(actor,kind,null,body);}
    @PutMapping("/admin/{kind}/{id}") public Object update(@RequestAttribute Actor actor,@PathVariable String kind,@PathVariable String id,@RequestBody Map<String,Object> body){return admin.save(actor,kind,id,body);}
    @PostMapping("/admin/{kind}/{id}/status") public Object toggle(@RequestAttribute Actor actor,@PathVariable String kind,@PathVariable String id,@RequestBody Map<String,Object> body){admin.toggle(actor,kind,id,body);return ok();}
    @PostMapping("/admin/users/{id}/password") public Object resetPassword(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){admin.resetPassword(actor,id,body);return ok();}
}
