// 【后端】【体检登记】整理预约对应的检查项目、报到地点和准备事项，供体检前后查看。
package cn.campushealth;

import java.util.*;
import org.springframework.stereotype.Service;
import static cn.campushealth.Database.*;

/** One service description for booking previews and persisted appointment instructions. */
@Service
public class CheckupGuide {
    final Database db;
    public CheckupGuide(Database db){this.db=db;}
    public Map<String,Object> forSchedule(String id){
        var guide=db.one("SELECT s.team_name,h.name AS hospitalName,h.address,h.phone,h.hours,t.name AS typeName,t.description,t.duration,t.preparation,t.service_flow AS serviceFlow,s.checkin_location AS checkinLocation,s.notes,CAST(s.exam_date AS CHAR) AS date,s.start_time AS start,s.end_time AS end,s.doctor_id AS doctorId,d.name AS doctorName,d.department AS doctorDepartment FROM exam_schedules s JOIN hospitals h ON h.id=s.hospital_id JOIN exam_types t ON t.id=s.type_id LEFT JOIN sys_users d ON d.id=s.doctor_id WHERE s.id=?",id);
        String teamName=str(guide,"team_name");
        guide.remove("team_name");
        if(!teamName.isEmpty())guide.put("team",ExamTeam.snapshot(db,id,teamName));
        return guide;
    }
}
