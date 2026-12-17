package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 健康问诊
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("consultation")
public class Consultation extends BaseEntity {

    private Long studentId;
    private Long doctorId;
    private String title;
    /** 学生描述的症状 */
    private String content;
    /** 图片地址，逗号分隔 */
    private String images;
    /** 0 待接诊 1 问诊中 2 已完成 3 已取消 */
    private Integer status;
    /** 诊断结论 / 病历 */
    private String diagnosis;
    /** 严重程度：普通 / 较重 / 紧急 */
    private String severity;
}
