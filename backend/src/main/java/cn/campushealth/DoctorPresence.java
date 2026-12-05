package cn.campushealth;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

@Service
public class DoctorPresence {
    final Database db;
    public DoctorPresence(Database db){this.db=db;}
    @Transactional public Object heartbeat(Actor actor,Map<String,Object> body){
        actor.require("doctor");
        if(body.containsKey("available"))mark(actor,bool(body.get("available")));
        else db.update("INSERT INTO doctor_presence(doctor_id,is_available,last_seen) VALUES(?,TRUE,?) ON DUPLICATE KEY UPDATE last_seen=VALUES(last_seen)",actor.id(),now());
        return view(actor.id());
    }
    public void mark(Actor actor,boolean available){
        db.update("INSERT INTO doctor_presence(doctor_id,is_available,last_seen) VALUES(?,?,?) ON DUPLICATE KEY UPDATE is_available=VALUES(is_available),last_seen=VALUES(last_seen)",actor.id(),available,now());
    }
    public boolean online(String doctor){
        return !doctor.isBlank() && db.count("SELECT COUNT(*) FROM doctor_presence p JOIN sys_users u ON u.id=p.doctor_id WHERE p.doctor_id=? AND p.is_available=TRUE AND p.last_seen>DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 90 SECOND) AND u.enabled=TRUE AND u.role='doctor'",doctor)>0;
    }
    public Object view(String doctor){
        var p=db.optional("SELECT is_available,last_seen FROM doctor_presence WHERE doctor_id=?",doctor);
        return map("available",p==null||bool(p.get("is_available")),"online",online(doctor));
    }
}
