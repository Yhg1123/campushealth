package com.example.questionnaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OptionRequest {

    @NotBlank(message = "选项内容不能为空")
    @Size(max = 500, message = "选项内容不能超过500个字符")
    private String content;

    private Integer sortOrder;
}
