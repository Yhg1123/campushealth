package cn.campushealth;

import java.time.LocalDateTime;

/** 问诊会话实体，对应 consultations 表。 */
public class Consultation {
    /** 问诊编号，形如 QZ+24 位十六进制。 */
    private String id;
    /** 发起问诊的学生用户编号。 */
    private String studentId;
    /** 接诊医生用户编号，待接诊时为空。 */
    private String doctorId;
    /** 问诊主题。 */
    private String subject;
    /** 学生首诊描述。 */
    private String description;
    /** 问诊状态：待接诊、进行中、已结束、已撤销。 */
    private String status;
    /** 创建时间。 */
    private LocalDateTime createdAt;
    /** 乐观锁版本号。 */
    private int version;
    /** 是否启用 AI 候诊助手。 */
    private boolean aiEnabled;
    /** 是否为课程模拟数据。 */
    private boolean simulated;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public String getDoctorId() { return doctorId; }
    public void setDoctorId(String doctorId) { this.doctorId = doctorId; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public boolean isAiEnabled() { return aiEnabled; }
    public void setAiEnabled(boolean aiEnabled) { this.aiEnabled = aiEnabled; }

    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
}
