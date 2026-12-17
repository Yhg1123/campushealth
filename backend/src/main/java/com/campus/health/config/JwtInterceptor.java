package com.campus.health.config;

import com.campus.health.common.BusinessException;
import com.campus.health.common.LoginUser;
import com.campus.health.common.RequireRole;
import com.campus.health.common.UserContext;
import com.campus.health.service.TokenBlacklistService;
import com.campus.health.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 登录与角色权限拦截器
 */
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final TokenBlacklistService tokenBlacklistService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        if (token == null || token.isBlank()) {
            throw new BusinessException(401, "请先登录");
        }
        LoginUser user;
        try {
            user = jwtUtil.parseToken(token);
        } catch (Exception e) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        // 退出登录后令牌进入 Redis 黑名单，剩余有效期内一律拒绝
        if (tokenBlacklistService.isRevoked(user.getTokenId())) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        UserContext.set(user);

        if (handler instanceof HandlerMethod method) {
            RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
            if (requireRole == null) {
                requireRole = method.getBeanType().getAnnotation(RequireRole.class);
            }
            if (requireRole != null && Arrays.stream(requireRole.value()).noneMatch(r -> r.equals(user.getRole()))) {
                throw new BusinessException(403, "当前角色无权访问该功能");
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
