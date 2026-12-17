package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 问卷选项
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("survey_option")
public class SurveyOption extends BaseEntity {

    private Long questionId;
    private String content;
    private Integer sort;
}
