package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 健康档案
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("health_record")
public class HealthRecord extends BaseEntity {

    private Long studentId;
    /** 身高 cm */
    private Double height;
    /** 体重 kg */
    private Double weight;
    /** 体质指数，自动计算 */
    private Double bmi;
    /** 血压，如 120/80 */
    private String bloodPressure;
    /** 心率 次/分 */
    private Integer heartRate;
    /** 血糖 mmol/L */
    private Double bloodSugar;
    /** 左眼视力 */
    private Double visionLeft;
    /** 右眼视力 */
    private Double visionRight;
    /** 过敏史 */
    private String allergy;
    /** 既往病史 */
    private String medicalHistory;
    /** 体检日期 */
    private LocalDate checkupDate;
    private Long hospitalId;
    private Long doctorId;
    private String remark;
}
