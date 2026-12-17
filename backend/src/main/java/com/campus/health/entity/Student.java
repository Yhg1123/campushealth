package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 高校学生
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("student")
public class Student extends BaseEntity {

    private String username;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /** 学号 */
    private String studentNo;
    private String name;
    /** 男 / 女 */
    private String gender;
    private LocalDate birthday;
    private String phone;
    private String email;
    /** 学院 */
    private String college;
    /** 专业 */
    private String major;
    /** 班级 */
    private String className;
    private String avatar;
    /** 身高 cm */
    private Double height;
    /** 体重 kg */
    private Double weight;
    /** 血型 */
    private String bloodType;
    /** 1 在读 0 离校 */
    private Integer status;
}
