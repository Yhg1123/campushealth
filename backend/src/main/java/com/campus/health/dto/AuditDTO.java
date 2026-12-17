package com.campus.health.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 通用审核参数
 */
@Data
public class AuditDTO {

    @NotBlank(message = "缺少业务主键")
    private Long id;

    /** 审核后状态 */
    private Integer status;

    /** 审核 / 点评意见 */
    private String auditRemark;
}
