package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 健康评级
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("health_rating")
public class HealthRating extends BaseEntity {

    private Long studentId;
    private Long recordId;
    /** A 优秀 B 良好 C 一般 D 需关注 */
    private String level;
    /** 综合得分 0-100 */
    private Integer score;
    /** 健康建议 */
    private String suggestion;
    private Long doctorId;
}
