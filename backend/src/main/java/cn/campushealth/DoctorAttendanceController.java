package cn.campushealth;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/doctor-attendance")
public class DoctorAttendanceController {
    final DoctorAttendance attendance;
    public DoctorAttendanceController(DoctorAttendance attendance){this.attendance=attendance;}
    @PostMapping("/check-in") public Object checkIn(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body){return attendance.checkIn(actor,body);}
    @PutMapping("/{id}") public Object update(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){attendance.update(actor,id,body);return BusinessController.ok();}
    @PostMapping("/{id}/check-out") public Object checkOut(@RequestAttribute Actor actor,@PathVariable String id,@RequestBody Map<String,Object> body){attendance.checkOut(actor,id,body);return BusinessController.ok();}
}
