package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 问诊会话消息（病历问诊记录）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("consultation_message")
public class ConsultationMessage extends BaseEntity {

    private Long consultationId;
    /** STUDENT / DOCTOR */
    private String senderType;
    private Long senderId;
    private String senderName;
    private String content;
    /** 1 为医生诊断结论 */
    private Integer diagnosisFlag;
}
