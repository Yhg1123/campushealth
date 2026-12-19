package com.example.questionnaire.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问卷封面：每份问卷最多一张，记录 MinIO 中的对象 key。
 */
@Data
@TableName("questionnaire_cover")
public class QuestionnaireCover {

    @TableId(type = IdType.INPUT)
    private Long questionnaireId;

    private String objectName;

    private String contentType;

    private Long fileSize;

    private LocalDateTime uploadedAt;
}
