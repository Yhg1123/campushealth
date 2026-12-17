package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 医院信息
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("hospital")
public class Hospital extends BaseEntity {

    private String name;
    private String address;
    private String phone;
    /** 等级：三甲 / 二甲 / 校医院 */
    private String level;
    /** 可预约时间段，逗号分隔 */
    private String timeSlots;
    private String description;
    private String imageUrl;
    /** 1 可预约 0 停用 */
    private Integer status;
}
