package cn.campushealth;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
public class ScheduleQueryController {
    private final AppointmentRepository repository;

    public ScheduleQueryController(AppointmentRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/schedules")
    public Object schedules(@RequestAttribute Actor actor, @RequestParam(defaultValue="") String date,
                            @RequestParam(defaultValue="") String typeId, @RequestParam(defaultValue="") String hospitalId,
                            @RequestParam(defaultValue="") String doctorId,
                            @RequestParam(defaultValue="") String period) {
        actor.require("student");
        LocalDate day;
        try { day = LocalDate.parse(date); }
        catch (DateTimeParseException e) { throw new ApiException(400,"请选择有效的体检日期。"); }
        ApiException.require(!day.isBefore(Database.today()),"不能查询过去的体检排班。");
        return repository.publishedSchedules(day,typeId,hospitalId,doctorId,period);
    }
}
