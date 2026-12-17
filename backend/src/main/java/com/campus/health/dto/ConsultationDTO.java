package com.campus.health.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 发起问诊
 */
@Data
public class ConsultationDTO {

    private Long id;

    private Long studentId;

    private Long doctorId;

    @NotBlank(message = "请填写问诊标题")
    private String title;

    @NotBlank(message = "请描述您的症状")
    private String content;

    /** 图片地址，逗号分隔 */
    private String images;

    /** 普通 / 较重 / 紧急 */
    private String severity;

    /** 医生诊断结论 */
    private String diagnosis;

    /** 医生回复内容 */
    private String replyContent;
}
