// 【后端】【体检预约】管理预约从占号、确认、改期到到场登记及结果归档的状态变化。
package cn.campushealth;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

// 【后端】功能模块 · 体检预约模块基础开发
@Service
public class AppointmentService {
    private final AppointmentNumbers numbers;
    final Database db;final AuthService auth;final CheckupGuide guides;final RiskReviewService risks;
    public AppointmentService(Database db,AppointmentNumbers numbers,AuthService auth,CheckupGuide guides,RiskReviewService risks){this.risks=risks;this.db=db;this.numbers=numbers;this.auth=auth;this.guides=guides;}
    void version(Map<String,Object> row,Map<String,Object> request){require(request.get("version") instanceof Number,"缺少记录版本，请刷新后重试。");conflict(((Number)row.get("version")).intValue()==((Number)request.get("version")).intValue(),"记录已发生变化，请刷新后重试。");}
    Map<String,Object> schedule(String id){return db.one("SELECT s.*,h.enabled AS hospital_enabled,h.service_kind,t.enabled AS type_enabled,d.enabled AS doctor_enabled,d.hospital_id AS doctor_hospital FROM exam_schedules s JOIN hospitals h ON h.id=s.hospital_id JOIN exam_types t ON t.id=s.type_id LEFT JOIN sys_users d ON d.id=s.doctor_id WHERE s.id=? FOR UPDATE",id);}
    void open(Map<String,Object> s){conflict(str(s,"service_kind").equals("campus"),"院外机构不开放直接预约，请先接受校医院医生检查。");if(s.get("doctor_id")!=null)conflict(bool(s.get("doctor_enabled"))&&str(s,"hospital_id").equals(str(s,"doctor_hospital")),"负责医生当前无法接诊，请联系管理员调整排班。");conflict(str(s,"status").equals("开放")&&bool(s.get("hospital_enabled"))&&bool(s.get("type_enabled")),"排班或关联服务已关闭。");LocalDate date=LocalDate.parse(str(s,"exam_date"));conflict(!date.isBefore(today()),"该排班已过期。");if(date.equals(today()))conflict(LocalTime.now(ZONE).isBefore(LocalTime.parse(str(s,"end_time"))),"该体检时段已结束。");}
    // 【后端】【体检预约】预约和改期共用编号校验，格式错误返回 400，有效编号查无排班才返回 404。
    private static String scheduleId(Map<String,Object> request){
        require(request.get("scheduleId") instanceof String,"排班编号必须是字符串。");
        return text(request,"scheduleId",48);
    }
    // 【后端】功能模块 · 学生在线体检预约功能开发
    // 【后端】功能模块 · 数据库事务与数据一致性完善
    @Transactional public Object book(Actor actor,Map<String,Object> request){
        actor.require("student");
        String scheduleId=scheduleId(request);
        // 同一学生可能从两个页面预约不同科室。先串行化该学生的提交，再检查排班和名额。
        db.one("SELECT id FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        return reserve(actor,schedule(scheduleId),null);
    }
    // 【后端】【体检预约】占号前核对重复记录和重叠时段，写入预约时同步更新余号。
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

    // 【后端】功能模块 · 预约状态流转与名额管理功能开发
    // 【后端】【预约管理】确认预约前核对责任医生、预约版本与当前状态。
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

    // 【后端】【体检预约】拒绝、取消或改期时释放原时段占用，避免重复归还名额。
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

    // 【后端】功能模块 · 预约改期。先锁学生，再按固定顺序锁两个排班，任何一步失败都回滚原名额。
    // 【后端】【预约改期】校验原时段和新时段，在同一事务内调整名额。
    @Transactional public Object reschedule(Actor actor,String id,Map<String,Object> request){
        actor.require("student");
        String targetId=scheduleId(request);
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

    // 【后端】【取消预约】区分学生取消和管理端处理，核对预约状态后释放名额。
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
    // 【后端】【体检登记】学生先报到，医生再核验到场，两个动作对应不同时间点。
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
    // 【后端】【体检预约】检查到期的未完成预约，按当前状态处理超时。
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
    // 【后端】功能模块 · 体检现场分项登记。仅组长核验到场，组员在核验后分别登记。
    private record Entry(Booking booking,List<String> assigned) {
        boolean grouped(){return assigned!=null;}
        Map<String,Object> collect(Map<String,Object> body,boolean submit){
            var s=booking.slot();
            return grouped()?ExamMeasurements.collect(body,str(s,"exam_date"),submit,assigned,assigned)
                :ExamMeasurements.collect(body,str(s,"type_id"),str(s,"exam_date"),submit);
        }
    }

    private Entry examBooking(Actor actor,String id){
        actor.require("doctor");
        var b=lockAppointment(id);
        List<String> assigned=null;
        if(str(b.slot(),"team_name").isEmpty())checkDoctor(actor,b,true);
        else{
            var m=db.optional("SELECT items_json FROM exam_schedule_members WHERE schedule_id=? AND doctor_id=?",
                b.slot().get("id"),actor.id());
            if(m==null)throw new ApiException(403,"仅本组医生可以登记检查。");
            assigned=ExamTeam.definitions((List<?>)db.decode(m.get("items_json"))).stream().map(ExamMeasurements.Item::key).toList();
            conflict(!assigned.isEmpty(),"未找到分配的检查项目。");
        }
        var a=b.row();
        conflict("已确认".equals(a.get("status"))&&!bool(a.get("is_simulated")),"仅已确认且未归档的预约可以登记结果。");
        return new Entry(b,assigned);
    }

    private Map<String,Object> draft(Actor actor,String id){
        var row=db.optional("SELECT revision,data_json,submitted_at FROM exam_result_drafts WHERE appointment_id=? AND doctor_id=? FOR UPDATE",id,actor.id());
        return row==null?map("revision",0):row;
    }
    private Map<String,Object> checkRevision(Actor actor,String id,Map<String,Object> request){
        var row=draft(actor,id);
        conflict(row.get("submitted_at")==null,"本人项目已经提交，请刷新后核对进度。");
        int revision=((Number)row.get("revision")).intValue();
        int expected=request.containsKey("draftRevision")?integer(request,"draftRevision",0,Integer.MAX_VALUE):0;
        conflict(revision==expected,"其他窗口已更新登记内容，请重新打开后核对。");
        return row;
    }

    // 【后端】【体检登记】打开录入页时按医生读取草稿与版本，写入时再比对版本。
    // 【后端】【体检结果录入】读取本人可填写的体检项目和草稿版本，分项提交与最终归档分开校验。
    @Transactional public Object examDraft(Actor actor,String id){
        var entry=examBooking(actor,id);
        var b=entry.booking();
        conflict(b.row().get("arrived_at")!=null,"请先核验学生到场。");
        var row=draft(actor,id);
        String typeId=str(b.slot(),"type_id");
        var items=entry.grouped()?ExamTeam.definitions(entry.assigned()):ExamMeasurements.ITEMS;
        var view=map("items",items,"required",entry.grouped()?entry.assigned():ExamMeasurements.required(typeId),
            "firstGroup",entry.grouped()?items.getFirst().group():ExamMeasurements.firstGroup(typeId),
            "revision",row.get("revision"),"version",b.row().get("version"),"data",db.decode(row.get("data_json")));
        if(entry.grouped()){
            boolean lead=actor.id().equals(b.slot().get("doctor_id"));
            var submissions=teamProgress(b);
            view.put("teamName",b.slot().get("team_name"));
            view.put("submitted",row.get("submitted_at")!=null);
            view.put("lead",lead);
            view.put("progress",submissions.stream().map(m->map("name",m.get("name"),"labels",m.get("labels"),"submitted",m.get("submittedAt")!=null)).toList());
            if(lead&&complete(submissions)){
                var review=combine(submissions);
                var metrics=ExamMeasurements.metrics(review);
                metrics.put("contributors",submissions);
                metrics.put("teamName",b.slot().get("team_name"));
                view.put("review",metrics);
            }
        }
        return view;
    }

    @Transactional public Object saveExamDraft(Actor actor,String id,Map<String,Object> request){
        return writeEntry(actor,id,request,false);
    }
    @Transactional public void submitItems(Actor actor,String id,Map<String,Object> request){
        writeEntry(actor,id,request,true);
    }
    // 【后端】【体检分工】组员暂存和提交共用写入流程，提交后由组长核对分项。
    private Object writeEntry(Actor actor,String id,Map<String,Object> request,boolean submit){
        var entry=examBooking(actor,id);
        conflict(entry.booking().row().get("arrived_at")!=null,"请先核验学生到场。");
        require(!submit||entry.grouped(),"个人排班请直接保存结果并归档。");
        version(entry.booking().row(),request);
        var previous=checkRevision(actor,id,request);
        int revision=((Number)previous.get("revision")).intValue();
        var data=entry.collect(request,submit);
        if(!submit&&entry.grouped()&&revision>0){
            var note=db.object(db.decode(previous.get("data_json"))).get("returnReason");
            if(note!=null)data.put("returnReason",note);
        }
        var timestamp=now();
        if(revision==0){
            db.insert("exam_result_drafts",map("appointment_id",id,"doctor_id",actor.id(),
                "revision",1,"data_json",db.encode(data),"updated_at",timestamp,
                "submitted_at",submit?timestamp:null,"signer",submit?actor.name():null));
            if(!submit)auth.audit(actor,"暂存体检登记",id);
        }else{
            db.update("""
                UPDATE exam_result_drafts SET data_json=?,updated_at=?,revision=revision+1,submitted_at=?,signer=?
                WHERE appointment_id=? AND doctor_id=?
                """,db.encode(data),timestamp,submit?timestamp:null,submit?actor.name():null,id,actor.id());
        }
        if(submit)auth.audit(actor,"提交体检分项",id);
        return map("revision",revision+1);
    }

    // 组长核对时仅退回指定医生的分项。提升预约版本，防止其他窗口基于旧结果归档。
    // 【后端】【体检分工】组长退回需修正的分项，保留其他成员已提交的结果。
    @Transactional public void returnItems(Actor actor,String id,Map<String,Object> request){
        var entry=examBooking(actor,id);
        var b=entry.booking();
        checkDoctor(actor,b,true);
        require(entry.grouped(),"仅体检组可以退回分项。");
        version(b.row(),request);
        String target=text(request,"doctorId",48),reason=str(request,"reason").strip();
        require(!reason.isEmpty()&&reason.length()<=300,"请填写退回原因，最多 300 字。");
        var rows=teamProgress(b);
        conflict(complete(rows),"请等待全组提交后再审核。");
        require(rows.stream().anyMatch(m->target.equals(m.get("doctorId"))),"请选择本组医生。");
        conflict(db.update("""
            UPDATE exam_result_drafts SET submitted_at=NULL,signer=NULL,updated_at=?,revision=revision+1,
                data_json=JSON_SET(data_json,'$.returnReason',?)
            WHERE appointment_id=? AND doctor_id=? AND submitted_at IS NOT NULL
            """,now(),reason,id,target)==1,"分项状态已变化，请重新核对。");
        db.update("UPDATE appointments SET version=version+1 WHERE id=?",id);
        auth.audit(actor,"退回体检分项",id);
    }

    // 只合并已签名的分项，不读取同组医生的草稿。预约行锁保证审核与归档之间数据一致。
    private List<Map<String,Object>> teamProgress(Booking b){
        var rows=db.list("""
            SELECT m.doctor_id AS doctorId,COALESCE(d.signer,u.name) AS name,m.items_json,
                d.submitted_at AS submittedAt,d.data_json
            FROM exam_schedule_members m JOIN sys_users u ON u.id=m.doctor_id
            LEFT JOIN exam_result_drafts d ON d.appointment_id=? AND d.doctor_id=m.doctor_id AND d.submitted_at IS NOT NULL
            WHERE m.schedule_id=? ORDER BY m.doctor_id
            """,b.row().get("id"),b.slot().get("id"));
        for(var m:rows){
            var keys=(List<?>)db.decode(m.remove("items_json"));
            m.put("labels",ExamTeam.definitions(keys).stream().map(ExamMeasurements.Item::label).toList());
            m.put("items",keys);
        }
        return rows;
    }
    private boolean complete(List<Map<String,Object>> rows){
        return rows.size()>=2&&rows.stream().allMatch(m->m.get("submittedAt")!=null);
    }
    // 【后端】【体检登记】按分工合并检查结果，交由 result 统一生成正式记录。
    private Map<String,Object> combine(List<Map<String,Object>> rows){
        conflict(complete(rows),"请等待全组医生提交所有检查项目后再归档。");
        var data=map();
        String latest="";
        for(var m:rows){
            var part=db.object(db.decode(m.remove("data_json")));
            for(var key:(List<?>)m.get("items")){
                conflict(part.get(key)!=null&&!data.containsKey(key),"分项记录不完整或重复，请核对。");
                data.put(key.toString(),part.get(key));
            }
            String date=str(part,"date");
            if(date.compareTo(latest)>0)latest=date;
            m.put("date",date);
            m.put("note",part.get("summary"));
            m.put("submittedAt",format(m.get("submittedAt")));
        }
        data.put("date",latest);
        data.put("contributors",rows);
        return data;
    }

    // 【后端】功能模块 · 体检结果录入与健康档案管理开发
    // 【后端】【体检结果】校验分项完成情况，将最终报告写入学生档案。
    @Transactional public void result(Actor actor,String id,Map<String,Object> request){
        var entry=examBooking(actor,id);
        var b=entry.booking();
        var a=b.row();var s=b.slot();
        checkDoctor(actor,b,true);
        version(a,request);
        Map<String,Object> data;
        if(entry.grouped()){
            conflict(a.get("arrived_at")!=null,"请先核验学生到场。");
            require(ExamMeasurements.ITEMS.stream().noneMatch(i->request.containsKey(i.key())),"汇总时不可改写分项测量值。");
            data=combine(teamProgress(b));
            data.put("summary",text(request,"summary",4000));
            data.put("recommendConsultation",bool(request.get("recommendConsultation")));
        }else{
            checkRevision(actor,id,request);
            data=entry.collect(request,true);
            conflict(a.get("arrived_at")!=null,"请先核验学生到场。");
        }
        var metrics=ExamMeasurements.metrics(data);
        if(entry.grouped()){
            metrics.put("contributors",data.get("contributors"));
            metrics.put("teamName",s.get("team_name"));
        }
        String date=str(data,"date"),summary=str(data,"summary");
        db.insert("exam_results",map("appointment_id",id,"doctor_id",actor.id(),"measured_on",date,
                "height",data.get("height"),"weight",data.get("weight"),"systolic",data.get("systolic"),"diastolic",data.get("diastolic"),
                "findings_json",db.encode(metrics.getOrDefault("findings",List.of())),"summary",summary,"created_at",now()));
        db.update("DELETE FROM exam_result_drafts WHERE appointment_id=?",id);
        db.insert("health_records",map("id",id("JK"),"student_id",a.get("student_id"),"type","体检结果","title",(a.get("guide_snapshot")==null?db.one("SELECT name FROM exam_types WHERE id=?",s.get("type_id")).get("name"):db.object(db.decode(a.get("guide_snapshot"))).get("typeName")),"record_date",date.toString(),"source_id",id,"operator_name",actor.name(),"summary",summary,"values_json",db.encode(metrics)));
        db.update("UPDATE appointments SET status='已完成',exam_date=?,student_notice_at=?,doctor_notice_at=NULL,version=version+1 WHERE id=?",date.toString(),now(),id);
        if(!bool(a.get("is_simulated")))risks.generate(actor,str(a,"student_id"),"体检归档",id);
        // A completed appointment keeps its historical consumption but is no longer an active duplicate lock.
        db.update("DELETE FROM appointment_slots WHERE appointment_id=?",id);auth.audit(actor,"录入体检结果并归档",id);
    }
}
