package cn.campushealth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import redis.clients.jedis.*;

// 【后端】【Redis】【登录页海报】只缓存已公开的轮播列表，不缓存管理员数据或图片访问许可。
@Component
final class LoginBannerCache {
    private static final TypeReference<List<Map<String,Object>>> LIST = new TypeReference<>() {};
    private final PosterService posters;
    private final ObjectMapper json;
    private final JedisPooled redis;
    // 单实例每次启动及每次修改后换代，隔离未完成的旧请求和重启前残留的键。
    private volatile UUID generation = UUID.randomUUID();

    LoginBannerCache(PosterService posters, ObjectMapper json,
                     @Value("${campus.redis.port:0}") int port,
                     @Value("${campus.redis.password:}") String password) {
        this.posters = posters;
        this.json = json;
        var config = DefaultJedisClientConfig.builder().connectionTimeoutMillis(250).socketTimeoutMillis(300);
        if (!password.isEmpty()) config.password(password);
        redis = port == 0 ? null : new JedisPooled(new HostAndPort("127.0.0.1", port), config.build());
    }

    record Result(List<Map<String,Object>> banners, String status) {}
    private String key() {
        return "campus:login-banners:" + Database.today() + ":" + generation;
    }

    Result read() {
        if (redis == null) return new Result(posters.loginList(false), "BYPASS");
        String key = key();
        try {
            String raw = redis.get(key);
            if (raw != null) {
                var cached = json.readValue(raw, LIST);
                if (cached != null && key.equals(key())) return new Result(cached, "HIT");
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException badValue) {
            // 无效 JSON 按未命中处理，重新查询并覆盖。
        } catch (redis.clients.jedis.exceptions.JedisException unavailable) {
            return new Result(posters.loginList(false), "BYPASS");
        }
        var rows = posters.loginList(false);
        if (!key.equals(key())) return new Result(posters.loginList(false), "BYPASS");
        try {
            redis.setex(key, 60, json.writeValueAsString(rows));
            return new Result(rows, "MISS");
        } catch (com.fasterxml.jackson.core.JsonProcessingException | redis.clients.jedis.exceptions.JedisException e) {
            return new Result(rows, "BYPASS");
        }
    }

    void changedAfterCommit() {
        if (redis == null) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                String old = key();
                generation = UUID.randomUUID();
                try { redis.del(old); }
                catch (redis.clients.jedis.exceptions.JedisException unavailable) {
                    // 旧键已不再被读取，等待自动过期，不影响已提交的业务操作。
                }
            }
        });
    }

    @PreDestroy void close() {
        if (redis != null) redis.close();
    }
}
