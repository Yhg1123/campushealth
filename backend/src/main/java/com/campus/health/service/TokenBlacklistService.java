package com.campus.health.service;

import com.campus.health.common.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 退出登录令牌黑名单
 *
 * <p>JWT 本身无状态，无法直接作废。这里在令牌签发时写入唯一 jti，
 * 用户退出登录后把 jti 写入 Redis 并设置 TTL（= 令牌剩余有效期），
 * 拦截器每次校验令牌时先查黑名单，从而实现「退出即失效」，且过期键自动清理。</p>
 *
 * <p>Redis 不可用时降级为不校验黑名单，保证登录功能本身不受影响。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final StringRedisTemplate redisTemplate;

    /** 作废令牌 */
    public void revoke(String tokenId, long ttlSeconds) {
        if (tokenId == null || tokenId.isBlank() || ttlSeconds <= 0) {
            return;
        }
        try {
            redisTemplate.opsForValue()
                    .set(RedisKeys.TOKEN_BLACKLIST + tokenId, "1", Duration.ofSeconds(ttlSeconds));
        } catch (DataAccessException e) {
            log.warn("写入令牌黑名单失败（Redis 不可用），令牌将自然过期：{}", e.getMessage());
        }
    }

    /** 令牌是否已被作废 */
    public boolean isRevoked(String tokenId) {
        if (tokenId == null || tokenId.isBlank()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeys.TOKEN_BLACKLIST + tokenId));
        } catch (DataAccessException e) {
            log.warn("查询令牌黑名单失败（Redis 不可用），按未作废处理：{}", e.getMessage());
            return false;
        }
    }
}
