package com.example.questionnaire.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AnswerRequest {

    @NotNull(message = "题目 id 不能为空")
    private Long questionId;

    /**
     * SINGLE：恰好一个；MULTIPLE：至少一个；TEXT/RATING：不传或空列表。
     */
    private List<Long> optionIds = new ArrayList<>();

    /**
     * TEXT：必填文本；RATING：必填 1~5 的整数；选择题不传。
     */
    @Size(max = 1000, message = "文本答案不能超过1000个字符")
    private String textAnswer;
}
