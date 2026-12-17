package com.campus.health.controller;

import com.campus.health.common.Result;
import com.campus.health.dto.LoginDTO;
import com.campus.health.dto.PasswordDTO;
import com.campus.health.service.AuthService;
import com.campus.health.vo.LoginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录鉴权接口
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** 三种角色统一登录入口 */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok("登录成功", authService.login(dto));
    }

    /** 获取当前登录用户资料 */
    @GetMapping("/current")
    public Result<Object> current() {
        return Result.ok(authService.currentUser());
    }

    /** 修改密码 */
    @PostMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordDTO dto) {
        authService.changePassword(dto);
        return Result.ok("密码修改成功", null);
    }

    /** 退出登录：作废当前令牌（写入 Redis 黑名单） */
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        String token = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7) : authorization;
        authService.logout(token);
        return Result.ok("已退出登录", null);
    }
}
