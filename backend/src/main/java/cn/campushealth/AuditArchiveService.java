package cn.campushealth;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

// 系统管理与权限控制 · 操作日志归档
@Service
class AuditArchiveService {
    private final Database db;
    private final AuthService auth;
    private final Optional<MinioAuditStore> storage;

    AuditArchiveService(Database db, AuthService auth, Optional<MinioAuditStore> storage) {
        this.db = db;
        this.auth = auth;
        this.storage = storage;
    }

    private LocalDate check(Actor actor, String date) {
        actor.require("admin");
        if (actor.mustChangePassword()) throw new ApiException(403, "请先修改初始密码。");
        try {
            LocalDate day = LocalDate.parse(date);
            ApiException.require(day.getYear() >= 1000 && !day.isAfter(Database.today()), "请选择今天或之前的日期。");
            return day;
        } catch (java.time.format.DateTimeParseException e) {
            throw new ApiException(400, "归档日期格式不正确。");
        }
    }

    private MinioAuditStore store() {
        return storage.orElseThrow(() -> new ApiException(503, "尚未启用日志归档。"));
    }

    Map<String,Object> list(Actor actor, String date) {
        LocalDate day = check(actor, date);
        return Map.of("enabled",storage.isPresent(),"files",storage.map(s -> s.list(day)).orElse(List.of()));
    }

    Map<String,Object> create(Actor actor, String date) {
        LocalDate day = check(actor, date);
        var target = store();
        // 以北京时间的连续两个零点为左右边界，不受日志页面分页和关键词影响。
        var rows = db.list("""
                SELECT id, DATE_FORMAT(occurred_at,'%Y-%m-%d %H:%i:%s') AS logged, actor_id, action, result
                FROM operation_logs WHERE occurred_at >= ? AND occurred_at < ? ORDER BY id LIMIT 10001
                """, start(day), start(day.plusDays(1)));
        ApiException.require(!rows.isEmpty(),"当天暂无操作日志。");
        if (rows.size() > 10000) throw new ApiException(413, "当天超过一万条记录，未生成不完整的归档。");
        UUID id = UUID.randomUUID();
        target.save(day, id, csv(rows));
        auth.audit(actor, "归档操作日志", day + "/" + id);
        return Map.of("id",id,"count",rows.size());
    }

    private static Timestamp start(LocalDate day) {
        return Timestamp.from(day.atStartOfDay(Database.ZONE).toInstant());
    }

    byte[] read(Actor actor, String date, String file) {
        LocalDate day = check(actor, date);
        UUID id;
        try {
            id = UUID.fromString(file);
        } catch (IllegalArgumentException e) {
            throw new ApiException(400,"归档编号格式不正确。");
        }
        ApiException.require(id.toString().equals(file),"归档编号格式不正确。");
        return store().read(day, id);
    }

    static byte[] csv(List<Map<String,Object>> rows) {
        StringBuilder out = new StringBuilder("\uFEFF日志编号,操作时间,操作人编号,操作类型,处理结果\r\n");
        for (var row : rows) {
            for (String field : List.of("id","logged","actor_id","action","result")) {
                String value = Database.str(row,field).replaceAll("[\\r\\n\\t]", " ");
                if (value.stripLeading().matches("^[=+@-].*")) value = "'" + value;
                if (!field.equals("id")) out.append(',');
                out.append('"').append(value.replace("\"","\"\"")).append('"');
            }
            out.append("\r\n");
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
}
