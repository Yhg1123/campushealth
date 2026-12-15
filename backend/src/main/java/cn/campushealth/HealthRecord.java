package cn.campushealth;

import java.time.LocalDate;

/** 健康档案记录实体，对应 health_records 表。 */
public class HealthRecord {
    /** 档案记录编号，形如 JK+24 位十六进制。 */
    private String id;
    /** 所属学生用户编号。 */
    private String studentId;
    /** 记录类型：健康问诊、体检结果、问卷评估、转诊建议等。 */
    private String type;
    /** 记录标题。 */
    private String title;
    /** 记录日期。 */
    private LocalDate recordDate;
    /** 关联来源编号（问诊、预约、问卷或转诊编号）。 */
    private String sourceId;
    /** 记录操作人姓名。 */
    private String operatorName;
    /** 记录摘要。 */
    private String summary;
    /** 结构化补充信息的 JSON 文本，可为空。 */
    private String valuesJson;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public LocalDate getRecordDate() { return recordDate; }
    public void setRecordDate(LocalDate recordDate) { this.recordDate = recordDate; }

    public String getSourceId() { return sourceId; }
    public void setSourceId(String sourceId) { this.sourceId = sourceId; }

    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getValuesJson() { return valuesJson; }
    public void setValuesJson(String valuesJson) { this.valuesJson = valuesJson; }
}
