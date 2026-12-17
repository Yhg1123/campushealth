package com.campus.health.vo;

import com.campus.health.entity.SurveyOption;
import com.campus.health.entity.SurveyQuestion;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 问卷题目（含选项）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class QuestionVO extends SurveyQuestion {

    private List<SurveyOption> options;
}
