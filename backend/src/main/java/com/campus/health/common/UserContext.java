package com.campus.health.common;

/**
 * 登录用户上下文
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BusinessException(401, "登录已过期，请重新登录");
        }
        return user;
    }

    public static LoginUser getOrNull() {
        return HOLDER.get();
    }

    public static Long userId() {
        return get().getId();
    }

    public static String role() {
        return get().getRole();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
