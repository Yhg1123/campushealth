package cn.campushealth;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 功能模块 · 体检预约模块基础开发
@Service
public class AppointmentService {
    private final AppointmentNumbers numbers;
    final Database db;final AuthService auth;final CheckupGuide guides;
    public AppointmentService(Database db,AppointmentNumbers numbers,AuthService auth,CheckupGuide guides){this.db=db;this.numbers=numbers;this.auth=auth;this.guides=guides;}
    void version(Map<String,Object> row,Map<String,Object> request){require(request.get("version") instanceof Number,"缺少记录版本，请刷新后重试。");conflict(((Number)row.get("version")).intValue()==((Number)request.get("version")).intValue(),"记录已发生变化，请刷新后重试。");}
    Map<String,Object> schedule(String id){return db.one("SELECT s.*,h.enabled AS hospital_enabled,h.service_kind,t.enabled AS type_enabled,d.enabled AS doctor_enabled,d.hospital_id AS doctor_hospital FROM exam_schedules s JOIN hospitals h ON h.id=s.hospital_id JOIN exam_types t ON t.id=s.type_id LEFT JOIN sys_users d ON d.id=s.doctor_id WHERE s.id=? FOR UPDATE",id);}
    void open(Map<String,Object> s){conflict(str(s,"service_kind").equals("campus"),"院外机构不开放直接预约，请先接受校医院医生检查。");if(s.get("doctor_id")!=null)conflict(bool(s.get("doctor_enabled"))&&str(s,"hospital_id").equals(str(s,"doctor_hospital")),"负责医生当前无法接诊，请联系管理员调整排班。");conflict(str(s,"status").equals("开放")&&bool(s.get("hospital_enabled"))&&bool(s.get("type_enabled")),"排班或关联服务已关闭。");LocalDate date=LocalDate.parse(str(s,"exam_date"));conflict(!date.isBefore(today()),"该排班已过期。");if(date.equals(today()))conflict(LocalTime.now(ZONE).isBefore(LocalTime.parse(str(s,"end_time"))),"该体检时段已结束。");}
    // 功能模块 · 学生在线体检预约功能开发
    // 功能模块 · 数据库事务与数据一致性完善
    @Transactional public Object book(Actor actor,Map<String,Object> request){
        actor.require("student");
        String scheduleId=text(request,"scheduleId",48);
        // 同一学生可能从两个页面预约不同科室。先串行化该学生的提交，再检查排班和名额。
        db.one("SELECT id FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        return reserve(actor,schedule(scheduleId),null);
    }
    private Object reserve(Actor actor,Map<String,Object> s,String previousId){
        String scheduleId=str(s,"id");
        open(s);
        conflict(db.count("SELECT COUNT(*) FROM appointment_slots WHERE student_id=? AND schedule_id=?",actor.id(),scheduleId)==0,"你已预约该时段。");
        // 已归档预约不再持有活动锁，但仍占用原排班和时段。学生行锁串行化并发提交。
        conflict(db.count("SELECT COUNT(*) FROM appointments WHERE student_id=? AND schedule_id=? AND status='已完成' AND is_simulated=FALSE",actor.id(),scheduleId)==0,"本时段体检已完成，不能重复预约。");
        conflict(db.count("""
                SELECT COUNT(*) FROM appointments a
                JOIN exam_schedules other ON other.id=a.schedule_id
                WHERE a.student_id=? AND a.is_simulated=FALSE AND a.status IN ('待确认','已确认','已完成') AND other.exam_date=?
                  AND other.start_time < ? AND other.end_time > ?
                """,actor.id(),s.get("exam_date"),s.get("end_time"),s.get("start_time"))==0,
                "与已有体检预约时间冲突，请在“我的预约”核对安排或选择其他时段。");
        conflict(db.update("UPDATE exam_schedules SET reserved=reserved+1,version=version+1 WHERE id=? AND reserved<capacity",scheduleId)==1,"该时段名额已满。");
        String id=id("YY");String number=numbers.insert(map("id",id,"student_id",actor.id(),"schedule_id",scheduleId,"status","待确认","reason","","created_at",now(),"doctor_notice_at",s.get("doctor_id")==null?null:now(),"guide_snapshot",db.encode(guides.forSchedule(scheduleId)),"previous_appointment_id",previousId));
        db.insert("appointment_slots",map("student_id",actor.id(),"schedule_id",scheduleId,"appointment_id",id));auth.audit(actor,"提交体检预约",id);return Map.of("id",id,"appointmentNumber",number);
    }
    private record Booking(Map<String,Object> row,Map<String,Object> slot) {}

    private Booking lockAppointment(String id){
        var lookup=db.one("SELECT schedule_id FROM appointments WHERE id=?",id);
        var slot=schedule(str(lookup,"schedule_id"));
        return new Booking(db.one("SELECT * FROM appointments WHERE id=? FOR UPDATE",id),slot);
    }

    private boolean ended(Map<String,Object> slot){
        var end=LocalDateTime.of(LocalDate.parse(str(slot,"exam_date")),LocalTime.parse(str(slot,"end_time")));
        return !LocalDateTime.now(ZONE).isBefore(end);
    }

    private void checkDoctor(Actor actor,Booking b,boolean allowShared){
        var slot=b.slot();
        if(!Objects.equals(actor.hospitalId(),str(slot,"hospital_id")) ||
                !(actor.id().equals(slot.get("doctor_id")) || (allowShared&&slot.get("doctor_id")==null)) ||
                (b.row().get("arrived_by")!=null&&!actor.id().equals(b.row().get("arrived_by"))))
            throw new ApiException(403,"仅负责本次体检的医生可以操作。");
    }

    // 功能模块 · 预约状态流转与名额管理功能开发
    @Transactional public void confirm(Actor actor,String id,Map<String,Object> request){
        actor.require("admin","doctor");
        var b=lockAppointment(id);
        if(actor.role().equals("doctor"))checkDoctor(actor,b,false);
        version(b.row(),request);
        conflict(!bool(b.row().get("is_simulated"))&&"待确认".equals(b.row().get("status")),"该预约当前不可确认。");
        open(b.slot());
        db.update("UPDATE appointments SET status='已确认',confirmed_at=?,student_notice_at=?,doctor_notice_at=?,version=version+1 WHERE id=?",
            now(),now(),actor.role().equals("admin")?now():null,id);
        auth.audit(actor,"确认体检预约",id);
    }

    private void release(Booking b,String status,String reason,boolean studentNotice,boolean doctorNotice){
        String id=str(b.row(),"id");
        conflict(db.update("DELETE FROM appointment_slots WHERE appointment_id=?",id)==1,"预约名额记录不一致，请联系管理员。");
        conflict(db.update("UPDATE exam_schedules SET reserved=reserved-1,version=version+1 WHERE id=? AND reserved>0",b.slot().get("id"))==1,"排班名额记录不一致。");
        db.update("UPDATE appointments SET status=?,reason=?,closed_at=?,student_notice_at=?,doctor_notice_at=?,version=version+1 WHERE id=?",
            status,reason,now(),studentNotice?now():null,doctorNotice?now():null,id);
    }

    private void beforeDeadline(Booking b,String action){
        if("已确认".equals(b.row().get("status"))){
            var cutoff=LocalDate.parse(str(b.slot(),"exam_date")).minusDays(1).atTime(18,0);
            conflict(!LocalDateTime.now(ZONE).isAfter(cutoff),"该预约已超过"+action+"截止时间，请联系管理员。");
        }
    }

    // 功能模块 · 预约改期。先锁学生，再按固定顺序锁两个排班，任何一步失败都回滚原名额。
    @Transactional public Object reschedule(Actor actor,String id,Map<String,Object> request){
        actor.require("student");
        String targetId=text(request,"scheduleId",48);
        db.one("SELECT id FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        var lookup=db.one("SELECT schedule_id,student_id FROM appointments WHERE id=?",id);
        if(!actor.id().equals(lookup.get("student_id")))throw new ApiException(403,"只能改期本人的预约。");
        String sourceId=str(lookup,"schedule_id");
        require(!sourceId.equals(targetId),"请选择其他时段。");
        var slots=new HashMap<String,Map<String,Object>>();
        for(String key:new TreeSet<>(List.of(sourceId,targetId)))slots.put(key,schedule(key));
        var source=slots.get(sourceId);
        var target=slots.get(targetId);
        var a=db.one("SELECT * FROM appointments WHERE id=? FOR UPDATE",id);
        version(a,request);
        conflict(!bool(a.get("is_simulated")) && Set.of("待确认","已确认").contains(str(a,"status"))
            && a.get("checked_in_at")==null && a.get("arrived_at")==null && !ended(source),"当前预约不可改期。");
        var original=new Booking(a,source);
        beforeDeadline(original,"改期");
        require(source.get("hospital_id").equals(target.get("hospital_id")) && source.get("type_id").equals(target.get("type_id")),
                "改期只能选择同科室、同体检项目的其他时段。");
        conflict(request.get("scheduleVersion") instanceof Number n && n.intValue()==((Number)target.get("version")).intValue(),
                "新排班已更新，请重新选择时段。");
        var start=LocalDate.parse(str(target,"exam_date")).atTime(LocalTime.parse(str(target,"start_time")));
        conflict(start.isAfter(LocalDateTime.now(ZONE)),"请选择尚未开始的时段。");
        require(!source.get("exam_date").equals(target.get("exam_date")) || !source.get("start_time").equals(target.get("start_time")),
                "请选择不同的体检时间。");
        release(original,"已改期","原时段已释放，请以新预约为准。",false,true);
        var result=reserve(actor,target,id);
        auth.audit(actor,"改期体检预约",id);
        return result;
    }

    @Transactional public void reject(Actor actor,String id,Map<String,Object> request){
        actor.require("doctor","admin");
        var b=lockAppointment(id);
        if(actor.role().equals("doctor"))checkDoctor(actor,b,false);
        version(b.row(),request);
        conflict(!bool(b.row().get("is_simulated"))&&"待确认".equals(b.row().get("status"))&&!ended(b.slot()),"仅可拒绝时段内尚未确认的预约。");
        release(b,"已拒绝",text(request,"reason",1000),true,actor.role().equals("admin"));
        auth.audit(actor,"拒绝体检预约",id);
    }

    @Transactional public void cancel(Actor actor,String id,Map<String,Object> request){
        actor.require("student","admin");
        var b=lockAppointment(id);
        var a=b.row();
        boolean student=actor.role().equals("student");
        if(student&&!actor.id().equals(str(a,"student_id")))throw new ApiException(403,"只能取消本人的预约。");
        version(a,request);
        conflict(Set.of("待确认","已确认").contains(str(a,"status"))&&a.get("arrived_at")==null&&!ended(b.slot()),"该预约当前不可取消。");
        if(student)beforeDeadline(b,"取消");
        release(b,"已取消",text(request,"reason",1000),!student,true);
        auth.audit(actor,"取消体检预约",id);
    }

    // 学生报到只通知医生，不能替代现场核验。
    @Transactional public void checkIn(Actor actor,String id,Map<String,Object> request){
        actor.require("student");
        var b=lockAppointment(id);
        var a=b.row();
        if(!actor.id().equals(a.get("student_id")))throw new ApiException(403,"只能为本人预约报到。");
        version(a,request);
        conflict(!bool(a.get("is_simulated"))&&"已确认".equals(a.get("status"))&&a.get("arrived_at")==null&&a.get("checked_in_at")==null,"当前预约不需要重复报到。");
        var clock=LocalDateTime.now(ZONE);
        conflict(clock.toLocalDate().toString().equals(str(b.slot(),"exam_date"))&&
            !clock.toLocalTime().isBefore(LocalTime.parse(str(b.slot(),"start_time")))&&!ended(b.slot()),"请在预约时段内到场后报到。");
        db.update("UPDATE appointments SET checked_in_at=?,doctor_notice_at=?,student_notice_at=NULL,version=version+1 WHERE id=?",now(),now(),id);
        auth.audit(actor,"学生体检报到",id);
    }

    // 由现场医生核验到场，已到场的预约允许在结束后补录检查结果。
    @Transactional public void arrive(Actor actor,String id,Map<String,Object> request){
        actor.require("doctor");
        var b=lockAppointment(id);
        checkDoctor(actor,b,true);
        version(b.row(),request);
        conflict(!bool(b.row().get("is_simulated"))&&"已确认".equals(b.row().get("status"))&&b.row().get("arrived_at")==null,"仅可核验已确认且尚未到场的预约。");
        conflict(today().toString().equals(str(b.slot(),"exam_date"))&&!ended(b.slot()),"请在预约当天、时段结束前核验到场。");
        db.update("UPDATE appointments SET arrived_at=?,arrived_by=?,doctor_notice_at=NULL,student_notice_at=?,version=version+1 WHERE id=?",now(),actor.id(),now(),id);
        auth.audit(actor,"确认体检到场",id);
    }

    @Transactional public void readNotice(Actor actor,String id,Map<String,Object> request){
        actor.require("student","doctor");
        var b=lockAppointment(id);
        boolean student=actor.role().equals("student");
        if(student&&!actor.id().equals(b.row().get("student_id")))throw new ApiException(403,"只能查看自己的预约消息。");
        if(!student)checkDoctor(actor,b,false);
        version(b.row(),request);
        db.update(student?"UPDATE appointments SET student_notice_at=NULL WHERE id=?":"UPDATE appointments SET doctor_notice_at=NULL WHERE id=?",id);
    }

    // 后台定时清理，读取工作台时也核对一次。与确认、取消及到场沿用相同的锁顺序。
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=30000,initialDelay=30000)
    @Transactional public void expireDue(){
        var clock=LocalDateTime.now(ZONE);
        var due=db.list("""
            SELECT a.id FROM appointments a JOIN exam_schedules s ON a.schedule_id=s.id
            WHERE a.status IN ('待确认','已确认') AND a.arrived_at IS NULL AND a.is_simulated=FALSE
              AND (s.exam_date<? OR (s.exam_date=? AND s.end_time<=?))
            ORDER BY s.id,a.id LIMIT 200
            """,clock.toLocalDate(),clock.toLocalDate(),clock.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        for(var item:due){
            String id=str(item,"id");
            var b=lockAppointment(id);
            var a=b.row();
            if(a.get("arrived_at")!=null||!Set.of("待确认","已确认").contains(a.get("status"))||!ended(b.slot()))continue;
            boolean missed="已确认".equals(a.get("status"))&&a.get("checked_in_at")==null;
            String reason=missed?"预约已确认，时段结束时没有报到或现场核验记录。":
                    a.get("checked_in_at")!=null?"已报到但时段内未完成现场核验，请联系科室":"时段结束前未确认预约";
            release(b,missed?"未到检":"已过期",reason,true,false);
            auth.audit(null,missed?"体检未到检":"体检预约过期",id,reason+" 已释放名额");
        }
    }
    // 功能模块 · 体检现场分项登记。暂存与归档使用同一预约锁及负责医生校验。
    private Booking examBooking(Actor actor,String id){
        actor.require("doctor");
        var b=lockAppointment(id);
        checkDoctor(actor,b,true);
        var a=b.row();
        conflict("已确认".equals(a.get("status"))&&!bool(a.get("is_simulated")),"仅已确认且未归档的预约可以登记结果。");
        return b;
    }
    private Map<String,Object> draft(Actor actor,String id){
        var row=db.optional("SELECT doctor_id,revision,data_json FROM exam_result_drafts WHERE appointment_id=? FOR UPDATE",id);
        if(row==null) return map("revision",0);
        if(!actor.id().equals(row.get("doctor_id")))throw new ApiException(403,"仅登记医生可继续录入。");
        return row;
    }
    private int checkRevision(Actor actor,String id,Map<String,Object> request){
        int revision=((Number)draft(actor,id).get("revision")).intValue();
        int expected=request.containsKey("draftRevision")?integer(request,"draftRevision",0,Integer.MAX_VALUE):0;
        conflict(revision==expected,"其他窗口已更新登记内容，请重新打开后核对。");
        return revision;
    }
    @Transactional public Object examDraft(Actor actor,String id){
        var b=examBooking(actor,id);
        conflict(b.row().get("arrived_at")!=null,"请先核验学生到场。");
        var row=draft(actor,id);
        String typeId=str(b.slot(),"type_id");
        return map("items",ExamMeasurements.ITEMS,"required",ExamMeasurements.required(typeId),
                "firstGroup",ExamMeasurements.firstGroup(typeId),"revision",row.get("revision"),
                "version",b.row().get("version"),"data",db.decode(row.get("data_json")));
    }
    @Transactional public Object saveExamDraft(Actor actor,String id,Map<String,Object> request){
        var b=examBooking(actor,id);
        version(b.row(),request);
        conflict(b.row().get("arrived_at")!=null,"请先核验学生到场。");
        int revision=checkRevision(actor,id,request);
        var data=ExamMeasurements.collect(request,str(b.slot(),"type_id"),str(b.slot(),"exam_date"),false);
        if(revision==0){
            db.insert("exam_result_drafts",map("appointment_id",id,"doctor_id",actor.id(),
                    "revision",1,"data_json",db.encode(data),"updated_at",now()));
            auth.audit(actor,"暂存体检登记",id);
        }else{
            db.update("UPDATE exam_result_drafts SET data_json=?,updated_at=?,revision=revision+1 WHERE appointment_id=?",
                    db.encode(data),now(),id);
        }
        return map("revision",revision+1);
    }
    // 功能模块 · 体检结果录入与健康档案管理开发
    @Transactional public void result(Actor actor,String id,Map<String,Object> request){
        var b=examBooking(actor,id);
        var a=b.row();var s=b.slot();
        version(a,request);
        var data=ExamMeasurements.collect(request,str(s,"type_id"),str(s,"exam_date"),true);
        conflict(a.get("arrived_at")!=null,"请先核验学生到场，再录入体检结果。");
        checkRevision(actor,id,request);
        var metrics=ExamMeasurements.metrics(data);
        String date=str(data,"date"),summary=str(data,"summary");
        db.insert("exam_results",map("appointment_id",id,"doctor_id",actor.id(),"measured_on",date,
                "height",data.get("height"),"weight",data.get("weight"),"systolic",data.get("systolic"),"diastolic",data.get("diastolic"),
                "findings_json",db.encode(metrics.getOrDefault("findings",List.of())),"summary",summary,"created_at",now()));
        db.update("DELETE FROM exam_result_drafts WHERE appointment_id=?",id);
        db.insert("health_records",map("id",id("JK"),"student_id",a.get("student_id"),"type","体检结果","title",(a.get("guide_snapshot")==null?db.one("SELECT name FROM exam_types WHERE id=?",s.get("type_id")).get("name"):db.object(db.decode(a.get("guide_snapshot"))).get("typeName")),"record_date",date.toString(),"source_id",id,"operator_name",actor.name(),"summary",summary,"values_json",db.encode(metrics)));
        db.update("UPDATE appointments SET status='已完成',exam_date=?,student_notice_at=?,doctor_notice_at=NULL,version=version+1 WHERE id=?",date.toString(),now(),id);
        // A completed appointment keeps its historical consumption but is no longer an active duplicate lock.
        db.update("DELETE FROM appointment_slots WHERE appointment_id=?",id);auth.audit(actor,"录入体检结果并归档",id);
    }
}
