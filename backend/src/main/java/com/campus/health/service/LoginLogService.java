package com.campus.health.service;

import com.campus.health.common.RedisKeys;
import com.campus.health.dto.LoginLogEntry;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 登录日志：异步写入 Redis List，管理端可查看最近登录情况
 *
 * <p>日志写入不参与主流程事务，用 {@code @Async} 丢给业务线程池执行，
 * 避免磁盘/网络 IO 拖慢登录接口；Redis List 用 LTRIM 限制长度，防止无限增长。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLogService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Async("healthExecutor")
    public void recordAsync(LoginLogEntry entry) {
        try {
            String json = objectMapper.writeValueAsString(entry);
            redisTemplate.opsForList().leftPush(RedisKeys.LOGIN_LOG, json);
            redisTemplate.opsForList().trim(RedisKeys.LOGIN_LOG, 0, RedisKeys.LOGIN_LOG_MAX - 1);
        } catch (DataAccessException e) {
            log.warn("登录日志写入 Redis 失败：{}", e.getMessage());
        } catch (Exception e) {
            log.warn("登录日志序列化失败：{}", e.getMessage());
        }
    }

    /** 最近登录记录（最新在前） */
    public List<LoginLogEntry> recent(int limit) {
        int size = Math.max(1, Math.min(limit, (int) RedisKeys.LOGIN_LOG_MAX));
        List<String> rows;
        try {
            rows = redisTemplate.opsForList().range(RedisKeys.LOGIN_LOG, 0, size - 1);
        } catch (DataAccessException e) {
            log.warn("读取登录日志失败：{}", e.getMessage());
            return Collections.emptyList();
        }
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<LoginLogEntry> result = new ArrayList<>(rows.size());
        for (String row : rows) {
            try {
                result.add(objectMapper.readValue(row, LoginLogEntry.class));
            } catch (Exception e) {
                log.debug("跳过无法解析的登录日志：{}", row);
            }
        }
        return result;
    }
}
