package cn.campushealth;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static cn.campushealth.BusinessController.ok;

@RestController
@RequestMapping("/api")
public class ConsultationController {
    private final ConsultationService consultations;
    private final ConsultationSessionService sessions;
    private final WorkspaceService views;

    public ConsultationController(ConsultationService consultations, ConsultationSessionService sessions, WorkspaceService views) {
        this.consultations = consultations;
        this.sessions = sessions;
        this.views = views;
    }

    @GetMapping("/consultations")
    public Object list(@RequestAttribute Actor actor) {
        return sessions.list(actor);
    }

    @GetMapping("/consultations/pending")
    public Object pending(@RequestAttribute Actor actor) {
        return sessions.pending(actor);
    }

    @GetMapping("/consultations/{id}")
    public Object detail(@RequestAttribute Actor actor, @PathVariable String id) {
        return sessions.detail(actor, id);
    }

    @GetMapping("/consultations/{id}/messages")
    public Object messages(@RequestAttribute Actor actor, @PathVariable String id,
                           @RequestParam(required = false) Long beforeId,
                           @RequestParam(required = false) Integer limit) {
        return sessions.messages(actor, id, beforeId, limit);
    }

    @PostMapping("/consultations")
    public Object create(@RequestAttribute Actor actor, @RequestBody Map<String, Object> body) {
        return consultations.create(actor, body);
    }

    @PostMapping("/consultations/{id}/accept")
    public Object accept(@RequestAttribute Actor actor, @PathVariable String id) {
        consultations.accept(actor, id);
        return ok();
    }

    @PostMapping("/consultations/{id}/messages")
    public Object reply(@RequestAttribute Actor actor, @PathVariable String id, @RequestBody Map<String, Object> body) {
        consultations.reply(actor, id, body);
        return ok();
    }

    @PostMapping("/consultations/{id}/withdraw")
    public Object withdraw(@RequestAttribute Actor actor, @PathVariable String id) {
        consultations.withdraw(actor, id);
        return ok();
    }

    @PostMapping("/consultations/{id}/close")
    public Object close(@RequestAttribute Actor actor, @PathVariable String id, @RequestBody Map<String, Object> body) {
        consultations.close(actor, id, body);
        return ok();
    }

    @GetMapping("/health-records/{studentId}")
    public Object records(@RequestAttribute Actor actor, @PathVariable String studentId) {
        views.requireStudentAccess(actor, studentId);
        return views.rows("""
                SELECT id,type,title,record_date AS date,source_id AS sourceId,operator_name AS operator,
                       summary,values_json AS `values`
                FROM health_records WHERE student_id=? ORDER BY record_date DESC
                """, studentId);
    }
}
