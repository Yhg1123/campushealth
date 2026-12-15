package com.example.questionnaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class QuestionnaireCreateRequest {

    @NotBlank(message = "问卷标题不能为空")
    @Size(max = 200, message = "问卷标题不能超过200个字符")
    private String title;

    @Size(max = 2000, message = "问卷描述不能超过2000个字符")
    private String description;

    /**
     * 可选：创建问卷时一并创建题目和选项。
     */
    @Valid
    private List<QuestionRequest> questions = new ArrayList<>();
}
