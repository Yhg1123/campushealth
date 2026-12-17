package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 病情预测
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("disease_prediction")
public class DiseasePrediction extends BaseEntity {

    private Long studentId;
    /** 症状描述 */
    private String symptoms;
    /** 预测结果 */
    private String diseaseName;
    /** 匹配概率 0-100 */
    private Double probability;
    /** 风险等级：低 / 中 / 高 */
    private String riskLevel;
    /** 健康建议 */
    private String suggestion;
    /** 参考科室 */
    private String department;
    private Long doctorId;
}
