package cn.campushealth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import redis.clients.jedis.*;
import redis.clients.jedis.exceptions.JedisException;
import cn.campushealth.AppointmentRepository.ExamType;

@Component
class ExamCatalogCache {
    private final ObjectMapper json;
    private final JedisPooled redis;
    private final String key = "campus:exam-types:" + UUID.randomUUID();
    private record Catalog(List<ExamType> types) {}

    ExamCatalogCache(ObjectMapper json, @Value("${CAMPUS_REDIS_HOST:}") String host,
                     @Value("${CAMPUS_REDIS_PORT:6379}") int port,
                     @Value("${CAMPUS_REDIS_PASSWORD:}") String password) {
        this.json = json;
        if (host.isBlank()) {
            redis = null;
        } else {
            var config = DefaultJedisClientConfig.builder().connectionTimeoutMillis(250).socketTimeoutMillis(250);
            if (!password.isEmpty()) config.password(password);
            redis = new JedisPooled(new HostAndPort(host, port), config.build());
        }
    }

    // A stale cache entry must never undo an administrator's edit or disable operation.
    List<ExamType> read(Supplier<List<String>> versions, Supplier<List<ExamType>> load) {
        if (redis == null) return load.get();
        try {
            String value = redis.get(key);
            if (value != null) {
                var cached = json.readValue(value, Catalog.class);
                if (cached != null && cached.types() != null && cached.types().stream().noneMatch(java.util.Objects::isNull)
                        && cached.types().stream().map(t -> t.id()+":"+t.version()).toList().equals(versions.get())) {
                    return cached.types();
                }
            }
        } catch (JedisException e) {
            return load.get();
        } catch (JsonProcessingException ignored) {
            // Replace unreadable entries with the MySQL result.
        }
        var rows = load.get();
        try {
            redis.setex(key, 120, json.writeValueAsString(new Catalog(rows)));
        } catch (JedisException | JsonProcessingException ignored) {
            // A cache failure must not prevent booking.
        }
        return rows;
    }

    @PreDestroy
    void close() {
        if (redis != null) redis.close();
    }
}
