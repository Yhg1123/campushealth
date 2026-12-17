package com.campus.health.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户（由 JWT 解析后放入 ThreadLocal）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Long id;
    private String username;
    private String name;
    /** ADMIN / STUDENT / DOCTOR */
    private String role;
    private String avatar;
    /** 令牌唯一标识（JWT jti），用于退出登录黑名单 */
    private String tokenId;

    public LoginUser(Long id, String username, String name, String role, String avatar) {
        this.id = id;
        this.username = username;
        this.name = name;
        this.role = role;
        this.avatar = avatar;
    }
}
