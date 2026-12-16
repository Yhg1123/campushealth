package cn.campushealth;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 按角色范围提供在线问诊会话列表、待接诊队列、会话详情与消息查询。 */
@Service
public class ConsultationSessionService {
    private final WorkspaceService views;
    private final Database db;

    public ConsultationSessionService(WorkspaceService views, Database db) {
        this.views = views;
        this.db = db;
    }

    public List<Map<String, Object>> list(Actor actor) {
        return switch (actor.role()) {
            case "student" -> views.consultations(actor, "WHERE c.student_id=?", actor.id());
            case "doctor" -> views.consultations(actor,
                    "WHERE c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL)", actor.id());
            default -> views.consultations(actor, "");
        };
    }

    public List<Map<String, Object>> pending(Actor actor) {
        actor.require("doctor", "admin");
        return views.consultations(actor, "WHERE c.status='待接诊' AND c.doctor_id IS NULL");
    }

    public Map<String, Object> detail(Actor actor, String id) {
        List<Map<String, Object>> rows = switch (actor.role()) {
            case "student" -> views.consultations(actor, "WHERE c.id=? AND c.student_id=?", id, actor.id());
            case "doctor" -> views.consultations(actor,
                    "WHERE c.id=? AND (c.doctor_id=? OR (c.status='待接诊' AND c.doctor_id IS NULL))", id, actor.id());
            default -> views.consultations(actor, "WHERE c.id=?", id);
        };
        if (rows.isEmpty()) {
            if (db.count("SELECT COUNT(*) FROM consultations WHERE id=?", id) > 0) {
                throw new ApiException(403, "无权查看该问诊。");
            }
            throw new ApiException(404, "问诊记录不存在。");
        }
        return rows.getFirst();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> messages(Actor actor, String id) {
        Object messages = detail(actor, id).get("messages");
        return messages instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }
}
