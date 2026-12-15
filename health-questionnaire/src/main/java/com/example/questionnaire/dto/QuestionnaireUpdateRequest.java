package com.example.questionnaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class QuestionnaireUpdateRequest {

    @NotBlank(message = "问卷标题不能为空")
    @Size(max = 200, message = "问卷标题不能超过200个字符")
    private String title;

    @Size(max = 2000, message = "问卷描述不能超过2000个字符")
    private String description;
}
