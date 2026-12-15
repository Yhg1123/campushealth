package com.example.questionnaire.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 答案明细：单选/多选保存 option_id；简答/评分保存 text_answer。
 * 多选题每选一个选项保存一条明细。
 */
@Data
@TableName("answer_item")
public class AnswerItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("record_id")
    private Long recordId;

    @TableField("question_id")
    private Long questionId;

    @TableField("option_id")
    private Long optionId;

    @TableField("text_answer")
    private String textAnswer;
}
