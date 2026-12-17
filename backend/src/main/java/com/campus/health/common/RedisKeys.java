package com.campus.health.common;

/**
 * Redis Key 规范：业务前缀 + 模块 + 业务标识，便于 redis-cli 中按前缀排查
 */
public final class RedisKeys {

    /** 已退出登录的令牌（jti）黑名单，value 为 1，TTL 与令牌剩余有效期一致 */
    public static final String TOKEN_BLACKLIST = "health:token:blacklist:";
    /** 登录日志（LIST，最新在前，仅保留最近 200 条） */
    public static final String LOGIN_LOG = "health:log:login";
    /** 登录日志最大保留条数 */
    public static final long LOGIN_LOG_MAX = 200L;

    private RedisKeys() {
    }
}
