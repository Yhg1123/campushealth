package com.example.questionnaire.service;

import com.example.questionnaire.vo.QuestionnaireDetailVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 已发布问卷详情缓存。
 *
 * <p>key：{@code questionnaire:published:{id}}，value：详情 JSON，TTL 10 分钟。
 * Redis 不可用时只记录日志并返回 null，调用方回退查 MySQL，保证模块在没装 Redis 的机器上也能启动。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionnaireCacheService {

    private static final String KEY_PREFIX = "questionnaire:published:";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public QuestionnaireDetailVO getPublished(Long id) {
        try {
            String json = redisTemplate.opsForValue().get(KEY_PREFIX + id);
            if (json == null || json.isBlank()) {
                return null;
            }
            return objectMapper.readValue(json, QuestionnaireDetailVO.class);
        } catch (Exception e) {
            log.warn("读取问卷缓存失败，回退数据库，id={}：{}", id, e.getMessage());
            return null;
        }
    }

    public void putPublished(Long id, QuestionnaireDetailVO detail) {
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + id, objectMapper.writeValueAsString(detail), TTL);
        } catch (Exception e) {
            log.warn("写入问卷缓存失败，id={}：{}", id, e.getMessage());
        }
    }

    /** 修改、发布、关闭、删除问卷时清掉缓存，避免读到旧版本。 */
    public void evict(Long id) {
        try {
            redisTemplate.delete(KEY_PREFIX + id);
        } catch (Exception e) {
            log.warn("删除问卷缓存失败，id={}：{}", id, e.getMessage());
        }
    }
}
