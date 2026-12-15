package com.example.questionnaire.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StatusUpdateRequest {

    /**
     * 0 草稿、1 已发布、2 已关闭。只允许 草稿->已发布、已发布->已关闭。
     */
    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态取值为 0、1、2")
    @Max(value = 2, message = "状态取值为 0、1、2")
    private Integer status;
}
