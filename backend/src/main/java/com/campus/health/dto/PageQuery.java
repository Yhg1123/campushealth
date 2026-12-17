package com.campus.health.dto;

import lombok.Data;

/**
 * 分页查询通用参数
 */
@Data
public class PageQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 关键字（姓名 / 学号 / 标题等） */
    private String keyword;

    /** 状态筛选 */
    private Integer status;

    /** 按当前登录学生过滤 */
    private Long studentId;

    private Long doctorId;

    private Long questionnaireId;
}
