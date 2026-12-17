package com.campus.health.vo;

import com.campus.health.entity.Questionnaire;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 问卷展示对象（含题目与统计）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class QuestionnaireVO extends Questionnaire {

    /** 题目数 */
    private Integer questionCount;

    /** 已提交回答数 */
    private Long answerCount;

    private List<QuestionVO> questions;

    /** 当前学生是否已作答 */
    private Boolean answered;
}
