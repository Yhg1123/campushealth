package com.example.questionnaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class SubmissionRequest {

    @Size(max = 100, message = "作答人标识不能超过100个字符")
    private String respondent;

    @NotEmpty(message = "答案不能为空")
    @Valid
    private List<AnswerRequest> answers;
}
