package com.example.questionnaire.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 题目表，题目属于问卷。
 */
@Data
@TableName("question")
public class Question {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("questionnaire_id")
    private Long questionnaireId;

    /**
     * SINGLE、MULTIPLE、TEXT、RATING。
     */
    private String type;

    private String title;

    @TableField("is_required")
    private Boolean required;

    @TableField("sort_order")
    private Integer sortOrder;
}
