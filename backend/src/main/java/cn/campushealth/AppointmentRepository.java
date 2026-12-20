package cn.campushealth;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.time.LocalDate;
import org.springframework.stereotype.Repository;

@Repository
public class AppointmentRepository {
    private final Database db;

    private final ExamCatalogCache cache;

    public AppointmentRepository(Database db, ExamCatalogCache cache) {
        this.db = db;
        this.cache = cache;
    }

    public record ExamType(String id, String name, String description, int duration,
                           String preparation, String serviceFlow, boolean enabled, int version) {}

    public record DoctorSchedule(String id, String hospitalId, String typeId, String date,
                                 String start, String end, int capacity, int reserved, String status,
                                 String doctorId, String checkinLocation, String notes, int version) {}

    public record Appointment(String id, String studentId, String scheduleId, String status,
                              String reason, String createdAt, String examDate, Object guide,
                              boolean isSimulated, String resultDoctorId, int version,
                              String confirmedAt, String cancelledAt, String completedAt) {}

    public List<ExamType> examTypes() {
        return cache.read(() -> db.jdbc.query("SELECT id,version FROM exam_types ORDER BY id",
                (rs,n) -> rs.getString("id")+":"+rs.getInt("version")), this::loadTypes);
    }

    private List<ExamType> loadTypes() {
        return db.jdbc.query("""
                SELECT id, name, description, duration, preparation, service_flow, enabled, version
                FROM exam_types ORDER BY id
                """, (rs, n) -> new ExamType(rs.getString("id"), rs.getString("name"),
                rs.getString("description"), rs.getInt("duration"), rs.getString("preparation"),
                rs.getString("service_flow"), rs.getBoolean("enabled"), rs.getInt("version")));
    }

    public List<DoctorSchedule> schedules() {
        return db.jdbc.query("""
                SELECT id, hospital_id, type_id, exam_date, start_time, end_time, capacity,
                       reserved, status, doctor_id, checkin_location, notes, version
                FROM exam_schedules ORDER BY exam_date, start_time, id
                """, (rs, n) -> new DoctorSchedule(rs.getString("id"), rs.getString("hospital_id"),
                rs.getString("type_id"), rs.getString("exam_date"), rs.getString("start_time"),
                rs.getString("end_time"), rs.getInt("capacity"), rs.getInt("reserved"),
                rs.getString("status"), rs.getString("doctor_id"), rs.getString("checkin_location"),
                rs.getString("notes"), rs.getInt("version")));
    }

    static String periodCondition(String period) {
        return switch (period) {
            case "" -> "";
            case "morning" -> " AND s.start_time < '12:00'";
            case "afternoon" -> " AND s.start_time >= '12:00' AND s.start_time < '18:00'";
            case "evening" -> " AND s.start_time >= '18:00'";
            default -> throw new ApiException(400,"请选择有效的排班时段。");
        };
    }

    public List<Map<String,Object>> publishedSchedules(LocalDate date, String typeId, String hospitalId, String doctorId, String period) {
        // Keep full slots visible so the calendar can distinguish them from missing schedules.
        var sql = new StringBuilder("""
                SELECT s.id, s.hospital_id AS hospitalId, s.type_id AS typeId,
                       DATE_FORMAT(s.exam_date,'%Y-%m-%d') AS date, s.start_time AS start, s.end_time AS end,
                       s.capacity, s.reserved, s.capacity-s.reserved AS remaining, s.status, s.version,
                       s.doctor_id AS doctorId, d.name AS doctorName, d.department AS doctorDepartment,
                       COALESCE(NULLIF(TRIM(s.checkin_location),''),h.address) AS checkinLocation, s.notes
                FROM exam_schedules s
                JOIN exam_types t ON t.id=s.type_id AND t.enabled=TRUE
                JOIN hospitals h ON h.id=s.hospital_id AND h.enabled=TRUE AND h.service_kind='campus'
                LEFT JOIN sys_users d ON d.id=s.doctor_id AND d.role='doctor'
                     AND d.enabled=TRUE AND d.hospital_id=s.hospital_id
                WHERE s.exam_date=? AND s.status='开放' AND (s.doctor_id IS NULL OR d.id IS NOT NULL)
                """);
        var args = new ArrayList<Object>();
        args.add(date);
        sql.append(periodCondition(period));
        if (!typeId.isBlank()) { sql.append(" AND s.type_id=?"); args.add(typeId); }
        if (!hospitalId.isBlank()) { sql.append(" AND s.hospital_id=?"); args.add(hospitalId); }
        if (!doctorId.isBlank()) { sql.append(" AND s.doctor_id=?"); args.add(doctorId); }
        return db.list(sql.append(" ORDER BY s.start_time,s.end_time,s.id").toString(), args.toArray());
    }

    public List<Appointment> appointments(Actor actor) {
        String scope;
        Object[] args;
        switch (actor.role()) {
            case "admin" -> {
                scope = "";
                args = new Object[0];
            }
            case "student" -> {
                scope = " WHERE a.student_id = ?";
                args = new Object[]{actor.id()};
            }
            case "doctor" -> {
                scope = """
                        JOIN exam_schedules s ON s.id = a.schedule_id
                        WHERE s.hospital_id = ? AND (s.doctor_id = ? OR s.doctor_id IS NULL)
                        """;
                args = new Object[]{actor.hospitalId(), actor.id()};
            }
            default -> throw new ApiException(403, "无权查看体检预约。");
        }
        // The booking guide is a snapshot. A later service rename must not change it.
        return db.jdbc.query("""
                SELECT a.id, a.student_id, a.schedule_id, a.status, a.reason, a.created_at,
                       a.exam_date, a.guide_snapshot, a.is_simulated, er.doctor_id, a.version,
                       a.confirmed_at, a.cancelled_at, a.completed_at
                FROM appointments a
                LEFT JOIN exam_results er ON er.appointment_id = a.id
                """ + scope + " ORDER BY a.created_at DESC, a.id DESC",
                (rs, n) -> new Appointment(rs.getString("id"), rs.getString("student_id"),
                        rs.getString("schedule_id"), rs.getString("status"), rs.getString("reason"),
                        Database.format(rs.getTimestamp("created_at")), rs.getString("exam_date"),
                        db.decode(rs.getString("guide_snapshot")), rs.getBoolean("is_simulated"),
                        rs.getString("doctor_id"), rs.getInt("version"),
                        Database.format(rs.getTimestamp("confirmed_at")),
                        Database.format(rs.getTimestamp("cancelled_at")),
                        Database.format(rs.getTimestamp("completed_at"))), args);
    }
}
