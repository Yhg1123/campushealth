package com.campus.health.util;

import com.campus.health.common.LoginUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 令牌工具
 *
 * <p>令牌中写入 jti（唯一标识）与 exp（过期时间）：jti 用于退出登录时加入 Redis 黑名单，
 * exp 用于计算黑名单键的 TTL，使黑名单不会无限增长。</p>
 */
@Component
public class JwtUtil {

    @Value("${health.jwt.secret}")
    private String secret;

    @Value("${health.jwt.expire-hours:12}")
    private long expireHours;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createToken(LoginUser user) {
        Date now = new Date();
        Date expire = new Date(now.getTime() + expireHours * 60 * 60 * 1000);
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("name", user.getName())
                .claim("role", user.getRole())
                .claim("avatar", user.getAvatar())
                .issuedAt(now)
                .expiration(expire)
                .signWith(key())
                .compact();
    }

    public LoginUser parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        LoginUser user = new LoginUser();
        user.setId(Long.valueOf(claims.getSubject()));
        user.setUsername(claims.get("username", String.class));
        user.setName(claims.get("name", String.class));
        user.setRole(claims.get("role", String.class));
        user.setAvatar(claims.get("avatar", String.class));
        user.setTokenId(claims.getId());
        return user;
    }

    /** 令牌剩余有效秒数，用于设置黑名单 TTL；已过期返回 0 */
    public long remainingSeconds(String token) {
        try {
            Date expiration = Jwts.parser()
                    .verifyWith(key())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload()
                    .getExpiration();
            long remaining = (expiration.getTime() - System.currentTimeMillis()) / 1000;
            return Math.max(remaining, 0);
        } catch (Exception e) {
            return 0;
        }
    }

    public long getExpireSeconds() {
        return expireHours * 60 * 60;
    }
}
