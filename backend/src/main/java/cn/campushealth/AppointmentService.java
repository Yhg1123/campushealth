package cn.campushealth;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

@Service
public class AppointmentService {
    final Database db;final AuthService auth;final CheckupGuide guides;
    public AppointmentService(Database db,AuthService auth,CheckupGuide guides){this.db=db;this.auth=auth;this.guides=guides;}
    void version(Map<String,Object> row,Map<String,Object> request){require(request.get("version") instanceof Number,"缺少记录版本，请刷新后重试。");conflict(((Number)row.get("version")).intValue()==((Number)request.get("version")).intValue(),"记录已发生变化，请刷新后重试。");}
    private record ExamSchedule(String hospitalId, String typeId, String doctorId, String doctorHospital,
                                LocalDate date, String start, LocalTime end, String status, String serviceKind,
                                boolean hospitalEnabled, boolean typeEnabled, boolean doctorEnabled) {}

    private record LockedAppointment(Map<String,Object> row, ExamSchedule schedule) {}

    private ExamSchedule lockSchedule(String id) {
        var row = db.one("""
                SELECT s.hospital_id, s.type_id, s.doctor_id, s.exam_date, s.start_time, s.end_time, s.status,
                       h.enabled AS hospital_enabled, h.service_kind, t.enabled AS type_enabled,
                       d.enabled AS doctor_enabled, d.hospital_id AS doctor_hospital
                FROM exam_schedules s JOIN hospitals h ON h.id=s.hospital_id
                JOIN exam_types t ON t.id=s.type_id LEFT JOIN sys_users d ON d.id=s.doctor_id
                WHERE s.id=? FOR UPDATE
                """, id);
        return new ExamSchedule(str(row,"hospital_id"), str(row,"type_id"), str(row,"doctor_id"),
                str(row,"doctor_hospital"), LocalDate.parse(str(row,"exam_date")), str(row,"start_time"), LocalTime.parse(str(row,"end_time")),
                str(row,"status"), str(row,"service_kind"), bool(row.get("hospital_enabled")),
                bool(row.get("type_enabled")), bool(row.get("doctor_enabled")));
    }

    private void requireOpen(ExamSchedule schedule) {
        conflict(schedule.serviceKind().equals("campus"),"院外机构不开放直接预约，请先接受校医院医生检查。");
        if (!schedule.doctorId().isEmpty()) {
            conflict(schedule.doctorEnabled() && schedule.hospitalId().equals(schedule.doctorHospital()),
                    "负责医生当前无法接诊，请联系管理员调整排班。");
        }
        conflict(schedule.status().equals("开放") && schedule.hospitalEnabled() && schedule.typeEnabled(),"排班或关联服务已关闭。");
        var now = LocalDateTime.now(ZONE);
        conflict(!schedule.date().isBefore(now.toLocalDate()),"该排班已过期。");
        if (schedule.date().equals(now.toLocalDate())) {
            conflict(now.toLocalTime().isBefore(schedule.end()),"该体检时段已结束。");
        }
    }
    @Transactional public Object book(Actor actor,Map<String,Object> request){
        actor.require("student");String scheduleId=text(request,"scheduleId",48);
        // Serialize bookings for one student across different schedules.
        db.one("SELECT id FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        var schedule=lockSchedule(scheduleId);
        requireOpen(schedule);
        conflict(db.count("SELECT COUNT(*) FROM appointment_slots WHERE student_id=? AND schedule_id=?",actor.id(),scheduleId)==0,"你已预约该时段。");
        // Completed visits keep their quota but no longer have an active slot row.
        conflict(db.count("""
                SELECT COUNT(*) FROM appointments
                WHERE student_id=? AND schedule_id=? AND status='已完成' AND is_simulated=FALSE
                """,actor.id(),scheduleId)==0,"你已完成该时段的体检，请选择其他时段。");
        // 结束与开始相接时允许连续预约。取消和完成时会释放 appointment_slots。
        conflict(db.count("""
                SELECT COUNT(*) FROM appointment_slots slot
                JOIN appointments a ON a.id=slot.appointment_id
                JOIN exam_schedules other ON other.id=slot.schedule_id
                WHERE slot.student_id=? AND a.is_simulated=FALSE AND other.exam_date=?
                  AND other.start_time < ? AND other.end_time > ?
                """,actor.id(),schedule.date(),schedule.end().toString(),schedule.start())==0,
                "与已有体检预约时间冲突，请在“我的预约”核对安排或选择其他时段。");
        conflict(db.update("UPDATE exam_schedules SET reserved=reserved+1,version=version+1 WHERE id=? AND reserved<capacity",scheduleId)==1,"该时段名额已满。");
        String id=id("YY");db.insert("appointments",map("id",id,"student_id",actor.id(),"schedule_id",scheduleId,"status","待确认","reason","","created_at",now(),"guide_snapshot",db.encode(guides.forSchedule(scheduleId))));
        db.insert("appointment_slots",map("student_id",actor.id(),"schedule_id",scheduleId,"appointment_id",id));auth.audit(actor,"提交体检预约",id);return Map.of("id",id);
    }
    private LockedAppointment lockAppointment(String id) {
        var lookup = db.one("SELECT schedule_id FROM appointments WHERE id=?",id);
        var schedule = lockSchedule(str(lookup,"schedule_id"));
        return new LockedAppointment(db.one("SELECT * FROM appointments WHERE id=? FOR UPDATE",id),schedule);
    }
    private void checkSlot(Map<String,Object> row, boolean release) {
        String where = " FROM appointment_slots WHERE appointment_id=? AND schedule_id=? AND student_id=?";
        Object[] args = {row.get("id"), row.get("schedule_id"), row.get("student_id")};
        int matched = release ? db.update("DELETE"+where,args) : db.count("SELECT COUNT(*)"+where,args);
        conflict(matched==1,"预约名额记录不一致，请联系管理员。");
    }

    @Transactional public void confirm(Actor actor,String id,Map<String,Object> request){
        actor.require("admin");
        var appointment=lockAppointment(id);
        var row=appointment.row();
        version(row,request);
        conflict(str(row,"status").equals("待确认"),"该预约当前不可确认。");
        requireOpen(appointment.schedule());
        checkSlot(row,false);
        db.update("UPDATE appointments SET status='已确认',confirmed_at=?,version=version+1 WHERE id=?",now(),id);
        auth.audit(actor,"确认体检预约",id);
    }
    @Transactional public void cancel(Actor actor,String id,Map<String,Object> request){
        actor.require("student","admin");var appointment=lockAppointment(id);var a=appointment.row();if(actor.role().equals("student")&&!actor.id().equals(str(a,"student_id")))throw new ApiException(403,"只能取消本人的预约。");version(a,request);
        conflict(Set.of("待确认","已确认").contains(str(a,"status")),"该预约当前不可取消。");String reason=text(request,"reason",1000);
        if(actor.role().equals("student")&&str(a,"status").equals("已确认")){LocalDateTime cutoff=appointment.schedule().date().minusDays(1).atTime(18,0);conflict(!LocalDateTime.now(ZONE).isAfter(cutoff),"该预约已超过取消截止时间，请联系管理员。");}
        checkSlot(a,true);
        conflict(db.update("UPDATE exam_schedules SET reserved=reserved-1,version=version+1 WHERE id=? AND reserved>0",a.get("schedule_id"))==1,"排班名额记录不一致。");
        db.update("UPDATE appointments SET status='已取消',cancelled_at=?,reason=?,version=version+1 WHERE id=?",now(),reason,id);auth.audit(actor,"取消体检预约",id);
    }
    double measure(Map<String,Object> request,String key,double min,double max){try{double n=Double.parseDouble(str(request,key));require(Double.isFinite(n)&&n>=min&&n<=max,key+" 超出允许范围。");return n;}catch(NumberFormatException e){throw new ApiException(400,key+" 必须为有效数值。");}}
    @Transactional public void result(Actor actor,String id,Map<String,Object> request){
        actor.require("doctor");var appointment=lockAppointment(id);var a=appointment.row();var schedule=appointment.schedule();if(!actor.hospitalId().equals(schedule.hospitalId())||(!schedule.doctorId().isEmpty()&&!actor.id().equals(schedule.doctorId())))throw new ApiException(403,"只能录入分配给本人或本院未分配医生的体检结果。");version(a,request);conflict(str(a,"status").equals("已确认"),"只有已确认且尚未录入结果的预约可以归档。");
        LocalDate date=LocalDate.parse(text(request,"date",10));require(!date.isAfter(today())&&!date.isBefore(schedule.date()),"测量日期不能晚于今天或早于预约体检日期。");
        double height=measure(request,"height",50,250),weight=measure(request,"weight",10,300),systolic=measure(request,"systolic",40,260),diastolic=measure(request,"diastolic",20,200);require(systolic>diastolic,"收缩压必须大于舒张压。");String summary=text(request,"summary",4000);
        db.insert("exam_results",map("appointment_id",id,"doctor_id",actor.id(),"measured_on",date.toString(),"height",height,"weight",weight,"systolic",systolic,"diastolic",diastolic,"summary",summary,"created_at",now()));
        var metrics=map("height",height,"weight",weight,"systolic",systolic,"diastolic",diastolic);
        if(bool(request.get("recommendConsultation")))metrics.put("recommendConsultation",true);
        db.insert("health_records",map("id",id("JK"),"student_id",a.get("student_id"),"type","体检结果","title",(a.get("guide_snapshot")==null?db.one("SELECT name FROM exam_types WHERE id=?",schedule.typeId()).get("name"):db.object(db.decode(a.get("guide_snapshot"))).get("typeName")),"record_date",date.toString(),"source_id",id,"operator_name",actor.name(),"summary",summary,"values_json",db.encode(metrics)));
        db.update("UPDATE appointments SET status='已完成',completed_at=?,exam_date=?,version=version+1 WHERE id=?",now(),date.toString(),id);
        // A completed appointment keeps its historical consumption but is no longer an active duplicate lock.
        checkSlot(a,true);
        auth.audit(actor,"录入体检结果并归档",id);
    }
}
