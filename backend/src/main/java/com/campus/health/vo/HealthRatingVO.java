package com.campus.health.vo;

import com.campus.health.entity.HealthRating;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 健康评级展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HealthRatingVO extends HealthRating {

    private String studentName;
    private String studentNo;
    private String college;
    private String doctorName;
    /** 评级对应的体检记录日期 */
    private String checkupDate;
}
