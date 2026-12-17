package com.campus.health.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录日志（写入 Redis List，管理端可查看最近记录）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginLogEntry {

    private String time;
    private String username;
    private String name;
    private String role;
    private String ip;
    private String result;
}
