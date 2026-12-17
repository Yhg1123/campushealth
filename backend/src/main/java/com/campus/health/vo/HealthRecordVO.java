package com.campus.health.vo;

import com.campus.health.entity.HealthRecord;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 健康档案展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HealthRecordVO extends HealthRecord {

    private String studentName;
    private String studentNo;
    private String college;
    private String className;
    private String hospitalName;
    private String doctorName;
    /** 当前评级 */
    private String ratingLevel;
    private Integer ratingScore;
}
