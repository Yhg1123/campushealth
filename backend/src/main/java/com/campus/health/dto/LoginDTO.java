package com.campus.health.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录参数
 */
@Data
public class LoginDTO {

    /** ADMIN / STUDENT / DOCTOR */
    @NotBlank(message = "请选择登录身份")
    private String role;

    @NotBlank(message = "请输入账号")
    private String username;

    @NotBlank(message = "请输入密码")
    private String password;
}
