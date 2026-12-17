package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 体检类型（体检套餐）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("checkup_type")
public class CheckupType extends BaseEntity {

    private String name;
    private BigDecimal price;
    /** 检查项目，逗号分隔 */
    private String items;
    private String description;
    /** 建议人群 */
    private String suitableCrowd;
    /** 1 上架 0 下架 */
    private Integer status;
}
