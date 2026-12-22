// 【后端】【体检预约】为体检时段分配预约编号，避免并发预约使用相同序号。
package cn.campushealth;

import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 【后端】功能模块 · 体检预约编号分配
@Component
public class AppointmentNumbers {
    private final Database db;

    public AppointmentNumbers(Database db) {
        this.db = db;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String insert(Map<String, Object> appointment) {
        String minute = db.one("""
                SELECT CONCAT(DATE_FORMAT(exam_date, '%Y%m%d'), REPLACE(start_time, ':', '')) AS minute_key
                FROM exam_schedules WHERE id = ? FOR UPDATE
                """, appointment.get("schedule_id")).get("minute_key").toString();

        // 同一体检分钟的计数行锁持有到预约事务结束。取消不回收序号，提交失败则一起回滚。
        db.update("""
                INSERT INTO appointment_number_counters (minute_key, last_seq) VALUES (?, 1)
                ON DUPLICATE KEY UPDATE last_seq = last_seq + 1
                """, minute);
        int seq = db.count("SELECT last_seq FROM appointment_number_counters WHERE minute_key = ? FOR UPDATE", minute);
        String number = minute + (seq < 10 ? "0" : "") + seq;
        appointment.put("appointment_number", number);
        db.insert("appointments", appointment);
        return number;
    }
}
