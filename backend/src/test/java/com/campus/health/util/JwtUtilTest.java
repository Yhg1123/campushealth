package com.campus.health.util;

import com.campus.health.common.LoginUser;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JWT 工具单元测试：签发、解析、篡改拦截、剩余有效期
 */
class JwtUtilTest {

    private static final String SECRET = "campus-health-management-system-jwt-secret-key-2024";

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", SECRET);
        ReflectionTestUtils.setField(jwtUtil, "expireHours", 12L);
    }

    @Test
    @DisplayName("签发后可正确解析出用户信息")
    void createAndParse() {
        LoginUser user = new LoginUser(9L, "2021001", "刘洋", "STUDENT", null);
        String token = jwtUtil.createToken(user);

        assertThat(token).isNotBlank();
        LoginUser parsed = jwtUtil.parseToken(token);
        assertThat(parsed.getId()).isEqualTo(9L);
        assertThat(parsed.getUsername()).isEqualTo("2021001");
        assertThat(parsed.getName()).isEqualTo("刘洋");
        assertThat(parsed.getRole()).isEqualTo("STUDENT");
        assertThat(parsed.getTokenId()).isNotBlank();
    }

    @Test
    @DisplayName("每次签发的 jti 唯一，可作为黑名单键")
    void tokenIdUnique() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            String token = jwtUtil.createToken(new LoginUser(1L, "admin", "王主任", "ADMIN", null));
            ids.add(jwtUtil.parseToken(token).getTokenId());
        }
        assertThat(ids).hasSize(20);
    }

    @Test
    @DisplayName("签名被篡改的令牌解析失败")
    void tamperedTokenRejected() {
        String token = jwtUtil.createToken(new LoginUser(1L, "admin", "王主任", "ADMIN", null));
        String tampered = token.substring(0, token.length() - 3) + "abc";
        assertThatThrownBy(() -> jwtUtil.parseToken(tampered)).isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("更换密钥后旧令牌失效")
    void otherSecretRejected() {
        String token = jwtUtil.createToken(new LoginUser(1L, "admin", "王主任", "ADMIN", null));

        JwtUtil other = new JwtUtil();
        ReflectionTestUtils.setField(other, "secret", "another-campus-health-secret-key-2024-abcdef");
        ReflectionTestUtils.setField(other, "expireHours", 12L);

        assertThatThrownBy(() -> other.parseToken(token)).isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("剩余有效期接近 12 小时，可用于设置黑名单 TTL")
    void remainingSeconds() {
        String token = jwtUtil.createToken(new LoginUser(1L, "admin", "王主任", "ADMIN", null));
        long remaining = jwtUtil.remainingSeconds(token);
        assertThat(remaining).isBetween(12 * 3600 - 60L, 12 * 3600 + 5L);
        assertThat(jwtUtil.getExpireSeconds()).isEqualTo(12 * 3600);
    }

    @Test
    @DisplayName("过期令牌解析抛出 ExpiredJwtException，剩余有效期为 0")
    void expiredToken() {
        JwtUtil shortLived = new JwtUtil();
        ReflectionTestUtils.setField(shortLived, "secret", SECRET);
        ReflectionTestUtils.setField(shortLived, "expireHours", 0L);
        String token = shortLived.createToken(new LoginUser(2L, "doctor01", "李医生", "DOCTOR", null));

        assertThatThrownBy(() -> shortLived.parseToken(token)).isInstanceOf(ExpiredJwtException.class);
        assertThat(shortLived.remainingSeconds(token)).isZero();
    }
}
