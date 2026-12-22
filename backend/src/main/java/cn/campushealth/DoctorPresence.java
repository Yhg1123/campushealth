// 【后端】【医生签到】根据医生心跳与有效班次判断在线状态，供候诊和接诊使用。
package cn.campushealth;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

@Service
public class DoctorPresence {
    // 【后端】功能模块 · 医生签到与智能候诊。工作台、学生问诊和候诊队列共用同一在岗判断。
    private static final String DUTY = """
        FROM doctor_attendance a
        JOIN sys_users u ON u.id=a.doctor_id AND u.hospital_id=a.hospital_id
        JOIN hospitals h ON h.id=a.hospital_id
        LEFT JOIN doctor_presence p ON p.doctor_id=a.doctor_id
        WHERE a.checked_out_at IS NULL AND a.expected_end_at>CURRENT_TIMESTAMP
          AND u.enabled=TRUE AND u.role='doctor' AND u.registration_status='approved'
          AND h.enabled=TRUE AND h.service_kind='campus'
        """;
    private static final String LIVE = "p.is_available=TRUE AND p.last_seen>DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 90 SECOND)";
    static final String ONLINE_DOCTORS = "SELECT 1 "+DUTY+" AND "+LIVE;

    final Database db;
    public DoctorPresence(Database db){this.db=db;}

    @Transactional public Object heartbeat(Actor actor,Map<String,Object> body){
        actor.require("doctor");
        boolean toggle=body.containsKey("available");
        if(toggle){
            ApiException.require(body.get("available") instanceof Boolean,"请选择接诊状态。");
            // 与签到、签退按相同顺序加锁，防止旧页面的操作更改下一班。
            db.one("SELECT id FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        }
        var current=view(actor.id());
        if(toggle){
            ApiException.conflict(current.get("attendanceId")!=null,"当前未签到或接诊已结束，请先签到。");
            ApiException.conflict(!body.containsKey("attendanceId")||current.get("attendanceId").equals(body.get("attendanceId")),"接诊班次已变更，请刷新后重试。");
            mark(actor,bool(body.get("available")));
        }else{
            if(current.get("attendanceId")==null)return current;
            // 重新连接只刷新心跳，保留本班医生主动选择的暂离。
            db.update("INSERT INTO doctor_presence(doctor_id,is_available,last_seen) VALUES(?,TRUE,?) ON DUPLICATE KEY UPDATE last_seen=VALUES(last_seen)",actor.id(),now());
        }
        return view(actor.id());
    }

    void mark(Actor actor,boolean available){
        db.update("INSERT INTO doctor_presence(doctor_id,is_available,last_seen) VALUES(?,?,?) ON DUPLICATE KEY UPDATE is_available=VALUES(is_available),last_seen=VALUES(last_seen)",actor.id(),available,now());
    }

    void resumeOnDuty(Actor actor){
        if(view(actor.id()).get("attendanceId")!=null)mark(actor,true);
    }

    public boolean online(String doctor){
        return !doctor.isBlank() && db.optional(ONLINE_DOCTORS+" AND a.doctor_id=? LIMIT 1",doctor)!=null;
    }

    public Map<String,Object> view(String doctor){
        var duty=db.optional("SELECT a.id,p.is_available,("+LIVE+") AS online "+DUTY+" AND a.doctor_id=? ORDER BY a.sequence_no DESC LIMIT 1",doctor);
        return map("attendanceId",duty==null?null:duty.get("id"),
            "available",duty!=null&&bool(duty.get("is_available")),"online",duty!=null&&bool(duty.get("online")));
    }
}
