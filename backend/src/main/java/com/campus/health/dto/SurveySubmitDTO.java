package com.campus.health.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 问卷提交
 */
@Data
public class SurveySubmitDTO {

    @NotNull(message = "缺少问卷ID")
    private Long questionnaireId;

    private Long studentId;

    private List<AnswerItem> answers;

    @Data
    public static class AnswerItem {
        private Long questionId;
        private String title;
        /** 单选/多选为选项文本（多选用英文逗号连接），简答为文本 */
        private String answer;
    }
}
