package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 问卷回答（提交记录）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("survey_answer")
public class SurveyAnswer extends BaseEntity {

    private Long questionnaireId;
    private Long studentId;
    /** 回答内容 JSON：[{questionId,title,answer}] */
    private String answerJson;
    /** 0 待审核 1 审核通过 2 驳回 */
    private Integer status;
    /** 医生点评 */
    private String auditRemark;
    private Long doctorId;
    private LocalDateTime auditTime;
}
