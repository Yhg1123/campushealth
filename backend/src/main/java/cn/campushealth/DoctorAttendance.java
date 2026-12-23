// 【后端】【医生签到】管理签到、暂离、恢复和签退，汇总当前班次及可接诊时间。
package cn.campushealth;

import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

/** 【后端】功能模块 · 医生在岗时段与在线接诊同步。 */
@Service
public class DoctorAttendance {
    final Database db;final AuthService auth;final DoctorPresence presence;
    public DoctorAttendance(Database db,AuthService auth,DoctorPresence presence){this.db=db;this.auth=auth;this.presence=presence;}
    LocalDateTime localNow(){return LocalDateTime.now(ZONE);}
    Timestamp end(Map<String,Object> body){
        String value=text(body,"endTime",5);
        try{
            ApiException.require(value.matches("\\d{2}:\\d{2}"),"请填写正确的接诊结束时间。");
            var time=LocalTime.parse(value);var current=localNow();var finish=current.toLocalDate().atTime(time);
            ApiException.require(finish.isAfter(current),"结束时间须晚于当前时间，且在当天以内。");
            return Timestamp.valueOf(finish);
        }catch(DateTimeParseException e){throw new ApiException(400,"请填写正确的接诊结束时间。");}
    }
    String note(Map<String,Object> body){String value=str(body,"note").trim();ApiException.require(value.length()<=300,"接诊说明最多300字。");return value;}
    Map<String,Object> lockDoctor(Actor actor){
        actor.require("doctor");
        var doctor=db.one("SELECT * FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        ApiException.require(str(doctor,"role").equals("doctor")&&bool(doctor.get("enabled"))&&str(doctor,"registration_status").equals("approved"),"医生账号当前不可签到。");
        ApiException.require(db.count("SELECT COUNT(*) FROM hospitals WHERE id=? AND enabled=TRUE AND service_kind='campus'",doctor.get("hospital_id"))==1,"请先由管理员配置有效的校内科室。");
        return doctor;
    }
    Map<String,Object> owned(Actor actor,String id){
        var row=db.one("SELECT * FROM doctor_attendance WHERE id=? FOR UPDATE",id);
        if(!actor.id().equals(str(row,"doctor_id")))throw new ApiException(403,"只能维护本人的签到记录。");
        return row;
    }
    boolean active(Map<String,Object> row){return row!=null&&row.get("checked_out_at")==null&&((Timestamp)row.get("expected_end_at")).toLocalDateTime().isAfter(localNow());}
    void version(Map<String,Object> row,Map<String,Object> body){ApiException.conflict(((Number)row.get("version")).intValue()==integer(body,"version",0,Integer.MAX_VALUE),"接诊安排已更新，请刷新后重试。");}
    // 【后端】【签到与签退】登记本班接诊时间、地点和安排，签退时关闭该班在线接诊。
    @Transactional public Object checkIn(Actor actor,Map<String,Object> body){
        var doctor=lockDoctor(actor);String location=text(body,"location",240),note=note(body);var finish=end(body);
        var previous=db.optional("SELECT * FROM doctor_attendance WHERE doctor_id=? AND checked_out_at IS NULL ORDER BY sequence_no DESC LIMIT 1 FOR UPDATE",actor.id());
        ApiException.conflict(!active(previous),"你已签到，请更新当前接诊安排或先签退。");
        // Finalize forgotten past sessions before creating another, retaining their actual end window.
        db.update("UPDATE doctor_attendance SET checked_out_at=expected_end_at,end_reason='expired',version=version+1 WHERE doctor_id=? AND checked_out_at IS NULL AND expected_end_at<=?",actor.id(),Timestamp.valueOf(localNow()));
        String id=id("DA");db.insert("doctor_attendance",map("id",id,"doctor_id",actor.id(),"hospital_id",doctor.get("hospital_id"),"checked_in_at",now(),"expected_end_at",finish,"location",location,"service_note",note));
        presence.mark(actor,true);
        auth.audit(actor,"医生签到",id,"开始在校接诊，预计 "+format(finish)+" 结束");return map("id",id);
    }
    @Transactional public void update(Actor actor,String id,Map<String,Object> body){
        var doctor=lockDoctor(actor);var row=owned(actor,id);version(row,body);
        ApiException.conflict(active(row)&&Objects.equals(doctor.get("hospital_id"),row.get("hospital_id")),"本次接诊已结束或科室已变更，请重新签到。");
        var finish=end(body);
        db.update("UPDATE doctor_attendance SET expected_end_at=?,location=?,service_note=?,version=version+1 WHERE id=?",finish,text(body,"location",240),note(body),id);
        auth.audit(actor,"更新接诊安排",id,"已调整本次接诊安排，预计 "+format(finish)+" 结束");
    }
    @Transactional public void checkOut(Actor actor,String id,Map<String,Object> body){
        actor.require("doctor");db.one("SELECT id FROM sys_users WHERE id=? FOR UPDATE",actor.id());var row=owned(actor,id);version(row,body);
        ApiException.conflict(row.get("checked_out_at")==null,"该记录已经签退。");
        var finish=(Timestamp)row.get("expected_end_at");var actual=now();
        db.update("UPDATE doctor_attendance SET checked_out_at=?,end_reason=?,version=version+1 WHERE id=?",actual.before(finish)?actual:finish,actual.before(finish)?"manual":"expired",id);
        presence.mark(actor,false);
        auth.audit(actor,"医生签退",id);
    }
    Map<String,Object> view(Map<String,Object> row){
        if(row==null)return null;
        return map("id",row.get("id"),"doctorId",row.get("doctor_id"),"hospitalId",row.get("hospital_id"),"checkedInAt",format(row.get("checked_in_at")),"expectedEndAt",format(row.get("expected_end_at")),"checkedOutAt",format(row.get("checked_out_at")),"location",row.get("location"),"note",row.get("service_note"),"version",row.get("version"),"onDuty",active(row),"status",active(row)?"在岗接诊":row.get("checked_out_at")!=null&&!str(row,"end_reason").equals("expired")?"已签退":"时段已结束");
    }
    public Object mine(Actor actor){
        if(!actor.role().equals("doctor"))return null;
        var rows=db.list("SELECT * FROM doctor_attendance WHERE doctor_id=? ORDER BY sequence_no DESC LIMIT 30",actor.id());
        var current=rows.stream().filter(this::active).findFirst().orElse(null);
        if(current!=null&&!actor.hospitalId().equals(str(current,"hospital_id")))current=null;
        return map("current",view(current),"history",rows.stream().map(this::view).toList());
    }
    // 【后端】【找医生】为学生整理可接诊医生、当班信息和排班摘要。
    public List<Map<String,Object>> directory(List<Map<String,Object>> schedules,List<Map<String,Object>> examTypes,LocalDateTime now){
        var doctors=db.list("SELECT u.id,u.name,u.hospital_id,h.name AS hospital_name,e.name AS external_name FROM sys_users u JOIN hospitals h ON h.id=u.hospital_id LEFT JOIN hospitals e ON e.id=u.external_hospital_id AND e.service_kind='external' AND e.enabled=TRUE WHERE u.role='doctor' AND u.enabled=TRUE AND u.registration_status='approved' AND h.enabled=TRUE AND h.service_kind='campus' ORDER BY u.name,u.id");
        var shifts=db.list("SELECT * FROM doctor_attendance WHERE checked_in_at>=? ORDER BY sequence_no DESC",Timestamp.valueOf(now.toLocalDate().atStartOfDay()));
        // 复用工作台按日期、时间排序的排班，让医生名片和选时段页使用同一次读取的余号。
        var typeNames = new HashMap<Object,Object>();
        for(var type:examTypes) if(bool(type.get("enabled"))) typeNames.put(type.get("id"),type.get("name"));
        String day = now.toLocalDate().toString(), time = now.toLocalTime().toString();
        var nextSlots = new HashMap<Object,List<Map<String,Object>>>();
        var byDoctor = new HashMap<Object,Object>();
        for(var doctor:doctors) byDoctor.put(doctor.get("id"),doctor.get("hospital_id"));
        for(var slot:schedules){
            var doctor = slot.get("doctorId");
            if(doctor==null || !Objects.equals(byDoctor.get(doctor),slot.get("hospitalId"))) continue;
            if(!"开放".equals(slot.get("status")) || !typeNames.containsKey(slot.get("typeId"))) continue;
            int date = str(slot,"date").compareTo(day);
            if(date<0 || (date==0 && str(slot,"end").compareTo(time)<=0)) continue;
            var next = nextSlots.computeIfAbsent(doctor,k->new ArrayList<>());
            if(next.size()>=3) continue;
            int remaining = ((Number)slot.get("capacity")).intValue()-((Number)slot.get("reserved")).intValue();
            next.add(map("id",slot.get("id"),"date",slot.get("date"),"start",slot.get("start"),"end",slot.get("end"),
                "location",slot.get("checkinLocation"),"typeName",typeNames.get(slot.get("typeId")),"remaining",remaining));
        }
        var result=new ArrayList<Map<String,Object>>();
        for(var d:doctors){
            var row=shifts.stream().filter(r->Objects.equals(r.get("doctor_id"),d.get("id"))&&Objects.equals(r.get("hospital_id"),d.get("hospital_id"))).findFirst().orElse(null);
            var next=nextSlots.getOrDefault(d.get("id"),List.of());
            result.add(map("id",d.get("id"),"doctorId",d.get("id"),"name",d.get("name"),"hospitalId",d.get("hospital_id"),"hospitalName",d.get("hospital_name"),"externalHospitalName",str(d,"external_name"),"onDuty",active(row),"status",row==null?"未签到":view(row).get("status"),"visit",view(row),"schedules",next));
        }
        return result;
    }
}
