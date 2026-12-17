package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 问卷题目
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("survey_question")
public class SurveyQuestion extends BaseEntity {

    private Long questionnaireId;
    private String title;
    /** 1 单选 2 多选 3 简答 */
    private Integer type;
    private Integer sort;
    /** 是否必答 1 是 0 否 */
    private Integer required;
}
