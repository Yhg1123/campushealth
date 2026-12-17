package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 问卷调查（问卷主体）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("questionnaire")
public class Questionnaire extends BaseEntity {

    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 1 已发布 0 草稿/已关闭 */
    private Integer status;
    /** 是否需要医生审核回答 */
    private Integer needAudit;
}
