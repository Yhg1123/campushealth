package cn.campushealth;

import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class AppointmentRepository {
    private final Database db;

    public AppointmentRepository(Database db) {
        this.db = db;
    }

    public record ExamType(String id, String name, String description, int duration,
                           String preparation, String serviceFlow, boolean enabled, int version) {}

    public record DoctorSchedule(String id, String hospitalId, String typeId, String date,
                                 String start, String end, int capacity, int reserved, String status,
                                 String doctorId, String checkinLocation, String notes, int version) {}

    public record Appointment(String id, String studentId, String scheduleId, String status,
                              String reason, String createdAt, String examDate, Object guide,
                              boolean isSimulated, String resultDoctorId, int version) {}

    public List<ExamType> examTypes() {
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
                       a.exam_date, a.guide_snapshot, a.is_simulated, er.doctor_id, a.version
                FROM appointments a
                LEFT JOIN exam_results er ON er.appointment_id = a.id
                """ + scope + " ORDER BY a.created_at DESC, a.id DESC",
                (rs, n) -> new Appointment(rs.getString("id"), rs.getString("student_id"),
                        rs.getString("schedule_id"), rs.getString("status"), rs.getString("reason"),
                        Database.format(rs.getTimestamp("created_at")), rs.getString("exam_date"),
                        db.decode(rs.getString("guide_snapshot")), rs.getBoolean("is_simulated"),
                        rs.getString("doctor_id"), rs.getInt("version")), args);
    }
}
