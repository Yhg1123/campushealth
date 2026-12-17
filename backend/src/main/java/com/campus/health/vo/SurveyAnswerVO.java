package com.campus.health.vo;

import com.campus.health.entity.SurveyAnswer;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 问卷回答展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SurveyAnswerVO extends SurveyAnswer {

    private String questionnaireTitle;
    private String studentName;
    private String studentNo;
    private String college;
    private String doctorName;
    private String statusText;
    /** 解析后的回答明细 */
    private List<AnswerDetail> details;

    @Data
    public static class AnswerDetail {
        private Long questionId;
        private String title;
        private String answer;
    }
}
