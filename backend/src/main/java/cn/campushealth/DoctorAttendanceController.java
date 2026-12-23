// 【后端】【医生签到】提供签到、更新在岗状态和签退接口，班次规则见 DoctorAttendance。
package cn.campushealth;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

// 【后端】功能模块 · 医生到岗与预约可视化功能完善
@RestController
@RequestMapping("/api/doctor-attendance")
public class DoctorAttendanceController {
    final DoctorAttendance attendance;
    public DoctorAttendanceController(DoctorAttendance attendance){this.attendance=attendance;}
    // 【后端】 【签到与签退】依次提供签到、修改当班安排和签退三个入口。
    @PostMapping("/check-in") public Object checkIn(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return attendance.checkIn(actor,body);}
    @PutMapping("/{id}") public Object update(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){attendance.update(actor,id,body);return BusinessController.ok();}
    @PostMapping("/{id}/check-out") public Object checkOut(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){attendance.checkOut(actor,id,body);return BusinessController.ok();}
}
