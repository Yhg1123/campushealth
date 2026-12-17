package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 医生
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("doctor")
public class Doctor extends BaseEntity {

    private String username;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    private String name;
    private String gender;
    /** 职称：主任医师 / 副主任医师 / 主治医师 */
    private String title;
    private String department;
    private Long hospitalId;
    private String phone;
    private String email;
    private String avatar;
    /** 擅长 / 简介 */
    private String introduction;
    /** 1 在职 0 停诊 */
    private Integer status;
}
