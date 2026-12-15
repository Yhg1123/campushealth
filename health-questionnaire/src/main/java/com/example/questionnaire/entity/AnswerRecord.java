package com.example.questionnaire.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一次作答记录（一份答卷），对应多条 AnswerItem。
 */
@Data
@TableName("answer_record")
public class AnswerRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("questionnaire_id")
    private Long questionnaireId;

    /**
     * 作答人标识，基础版本允许匿名或填昵称。
     */
    private String respondent;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;
}
