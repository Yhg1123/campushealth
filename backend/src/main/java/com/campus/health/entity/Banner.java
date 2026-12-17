package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 首页轮播图
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("banner")
public class Banner extends BaseEntity {

    private String title;
    private String imageUrl;
    private String linkUrl;
    private Integer sort;
    /** 1 显示 0 隐藏 */
    private Integer status;
    private String remark;
}
