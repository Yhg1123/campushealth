package com.example.questionnaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class QuestionRequest {

    @NotBlank(message = "题目内容不能为空")
    @Size(max = 500, message = "题目内容不能超过500个字符")
    private String title;

    @NotBlank(message = "题型不能为空")
    @Pattern(regexp = "SINGLE|MULTIPLE|TEXT|RATING",
            message = "题型只能是 SINGLE、MULTIPLE、TEXT、RATING")
    private String type;

    @NotNull(message = "是否必填不能为空")
    private Boolean required = false;

    private Integer sortOrder;

    /**
     * SINGLE/MULTIPLE 题目必填，至少两个选项；TEXT/RATING 题目不能有选项。
     */
    @Valid
    private List<OptionRequest> options = new ArrayList<>();
}
