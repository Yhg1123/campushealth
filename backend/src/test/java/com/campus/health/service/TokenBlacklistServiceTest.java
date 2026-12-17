package com.campus.health.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 令牌黑名单单元测试：写入 TTL、命中判断、Redis 故障降级
 */
class TokenBlacklistServiceTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private TokenBlacklistService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new TokenBlacklistService(redisTemplate);
    }

    @Test
    @DisplayName("作废令牌：key 带业务前缀，TTL 与剩余有效期一致")
    void revoke() {
        service.revoke("jti-1", 3600L);
        verify(valueOperations).set("health:token:blacklist:jti-1", "1", Duration.ofSeconds(3600));
    }

    @Test
    @DisplayName("空令牌或无效 TTL 不写入 Redis")
    void revokeInvalid() {
        service.revoke(null, 3600L);
        service.revoke("  ", 3600L);
        service.revoke("jti-2", 0L);
        service.revoke("jti-3", -5L);
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("黑名单命中返回 true，未命中返回 false")
    void isRevoked() {
        when(redisTemplate.hasKey("health:token:blacklist:jti-1")).thenReturn(true);
        when(redisTemplate.hasKey("health:token:blacklist:jti-9")).thenReturn(false);

        assertThat(service.isRevoked("jti-1")).isTrue();
        assertThat(service.isRevoked("jti-9")).isFalse();
        assertThat(service.isRevoked(null)).isFalse();
        assertThat(service.isRevoked("")).isFalse();
    }

    @Test
    @DisplayName("Redis 故障时降级为未作废，不影响正常登录")
    void redisDownFallback() {
        when(redisTemplate.hasKey(anyString())).thenThrow(new RedisConnectionFailureException("redis down"));
        when(redisTemplate.opsForValue()).thenThrow(new RedisConnectionFailureException("redis down"));

        assertThat(service.isRevoked("jti-1")).isFalse();
        service.revoke("jti-1", 3600L); // 不抛异常
    }
}
