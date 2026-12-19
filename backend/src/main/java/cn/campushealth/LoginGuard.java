package cn.campushealth;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

// 用户认证与权限管理 · 登录尝试次数由同一项目下的服务实例共享。
@Component
final class LoginGuard {
    static final int LIMIT = 8;
    static final int WINDOW = 60;
    private static final DefaultRedisScript<Long> RESERVE = new DefaultRedisScript<>("""
        local count = redis.call('INCR', KEYS[1])
        if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
        if count > tonumber(ARGV[2]) then
            return math.max(1, redis.call('TTL', KEYS[1]))
        end
        return 0
        """, Long.class);

    private record Window(int count, long until) {}
    private final ConcurrentHashMap<String, Window> local = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis;
    private final boolean shared;
    private final String prefix;

    LoginGuard(StringRedisTemplate redis, @Value("${campus.redis.enabled:false}") boolean shared,
               @Value("${campus.project-id}") String project) {
        this.redis = redis;
        this.shared = shared;
        this.prefix = "campus:" + project + ":login:";
    }

    String key(String address, String username) {
        return prefix + AuthService.hash(address + ":" + username.trim().toLowerCase(Locale.ROOT));
    }

    // 在密码校验前占用一次名额，避免并发请求同时通过计数检查。
    void reserve(String key) {
        long remaining;
        if (shared) {
            try {
                Long seconds = redis.execute(RESERVE, List.of(key), String.valueOf(WINDOW), String.valueOf(LIMIT));
                if (seconds == null) throw unavailable();
                remaining = seconds;
            } catch (DataAccessException e) {
                throw unavailable();
            }
        } else {
            long now = System.currentTimeMillis();
            if (local.size() > 10000) local.entrySet().removeIf(e -> e.getValue().until <= now);
            Window w = local.compute(key, (k, prior) -> prior == null || prior.until <= now
                    ? new Window(1, now + WINDOW * 1000L) : new Window(prior.count + 1, prior.until));
            remaining = w.count > LIMIT ? (w.until - now + 999) / 1000 : 0;
        }
        if (remaining > 0) throw new Throttled(remaining);
    }

    void clear(String key) {
        if (!shared) {
            local.remove(key);
            return;
        }
        try {
            redis.delete(key);
        } catch (DataAccessException e) {
            throw unavailable();
        }
    }

    private ApiException unavailable() {
        return new ApiException(503, "登录保护服务暂时不可用，请稍后重试。");
    }

    static final class Throttled extends ApiException {
        final long seconds;
        Throttled(long seconds) {
            super(429, "登录尝试过多，请稍后重试。");
            this.seconds = seconds;
        }
    }
}
