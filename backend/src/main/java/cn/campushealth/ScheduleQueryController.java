// 【后端】【体检排班】按日期与时段查询可约安排，供学生选时段时刷新。
package cn.campushealth;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import static cn.campushealth.ApiException.require;

// 【后端】功能模块 · 学生按日期、科室、检查项目、医生和时段查询校内排班。
@RestController
@RequestMapping("/api/appointments")
public class ScheduleQueryController {
    private final WorkspaceService views;
    public ScheduleQueryController(WorkspaceService views){this.views=views;}

    // 【后端】 【体检排班】学生按日期、科室、项目或医生查询可预约的时段。
    @GetMapping("/schedules")
    public Object schedules(@RequestAttribute Actor actor,@RequestParam(defaultValue="") String date,
            @RequestParam(defaultValue="") String typeId,@RequestParam(defaultValue="") String hospitalId,
            @RequestParam(defaultValue="") String doctorId,@RequestParam(defaultValue="") String period){
        actor.require("student");
        LocalDate day;
        try{day=LocalDate.parse(date);}
        catch(DateTimeParseException error){throw new ApiException(400,"请选择有效的体检日期。");}
        var clock=LocalDateTime.now(Database.ZONE);
        require(!day.isBefore(clock.toLocalDate()),"不能查询过去的体检排班。");
        var sql=new StringBuilder("""
            SELECT s.id,s.hospital_id AS hospitalId,s.type_id AS typeId,t.name AS typeName,
                s.exam_date AS date,s.start_time AS start,s.end_time AS end,s.status,s.version,
                s.capacity,s.reserved,s.capacity-s.reserved AS remaining,
                s.doctor_id AS doctorId,d.name AS doctorName,d.department AS doctorDepartment,
                COALESCE(NULLIF(TRIM(s.checkin_location),''),h.address) AS checkinLocation,s.notes
            FROM exam_schedules s JOIN exam_types t ON t.id=s.type_id AND t.enabled=TRUE
            JOIN hospitals h ON h.id=s.hospital_id AND h.enabled=TRUE AND h.service_kind='campus'
            LEFT JOIN sys_users d ON d.id=s.doctor_id AND d.role='doctor' AND d.enabled=TRUE AND d.hospital_id=s.hospital_id
            WHERE s.exam_date=? AND s.status='开放' AND (s.doctor_id IS NULL OR d.id IS NOT NULL)
            """);
        var args=new ArrayList<Object>();
        args.add(day);
        if(day.equals(clock.toLocalDate())){
            sql.append(" AND s.end_time>?");
            args.add(clock.toLocalTime().toString().substring(0,5));
        }
        sql.append(switch(period){
            case "" -> "";
            case "morning" -> " AND s.start_time<'12:00'";
            case "afternoon" -> " AND s.start_time>='12:00' AND s.start_time<'18:00'";
            case "evening" -> " AND s.start_time>='18:00'";
            default -> throw new ApiException(400,"请选择有效的时段。");
        });
        if(!typeId.isBlank()){sql.append(" AND s.type_id=?");args.add(typeId.trim());}
        if(!hospitalId.isBlank()){sql.append(" AND s.hospital_id=?");args.add(hospitalId.trim());}
        if(!doctorId.isBlank()){sql.append(" AND s.doctor_id=?");args.add(doctorId.trim());}
        return views.rows(sql.append(" ORDER BY s.start_time,s.end_time,s.id").toString(),args.toArray());
    }
}
