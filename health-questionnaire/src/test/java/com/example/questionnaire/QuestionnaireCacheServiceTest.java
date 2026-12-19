package com.example.questionnaire;

import com.example.questionnaire.service.QuestionnaireCacheService;
import com.example.questionnaire.vo.QuestionnaireDetailVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 作业二单元测试：Redis 缓存命中、写入和失效。
 */
@ExtendWith(MockitoExtension.class)
class QuestionnaireCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private QuestionnaireCacheService cacheService;

    @BeforeEach
    void setUp() {
        cacheService = new QuestionnaireCacheService(redisTemplate, objectMapper);
    }

    @Test
    void shouldReadPublishedDetailFromRedis() throws Exception {
        QuestionnaireDetailVO detail = new QuestionnaireDetailVO();
        detail.setId(7L);
        detail.setTitle("睡眠问卷");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("questionnaire:published:7"))
                .thenReturn(objectMapper.writeValueAsString(detail));

        QuestionnaireDetailVO cached = cacheService.getPublished(7L);

        assertEquals("睡眠问卷", cached.getTitle());
        assertEquals(7L, cached.getId());
    }

    @Test
    void shouldWritePublishedDetailWithTenMinuteTtl() throws Exception {
        QuestionnaireDetailVO detail = new QuestionnaireDetailVO();
        detail.setId(8L);
        detail.setTitle("运动问卷");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        cacheService.putPublished(8L, detail);

        verify(valueOperations).set(eq("questionnaire:published:8"), anyString(), eq(Duration.ofMinutes(10)));
    }

    @Test
    void shouldEvictCacheWhenQuestionnaireChanges() {
        cacheService.evict(9L);
        verify(redisTemplate).delete("questionnaire:published:9");
    }

    @Test
    void shouldFallbackToNullWhenRedisFails() {
        when(redisTemplate.opsForValue()).thenThrow(new RuntimeException("redis down"));
        assertNull(cacheService.getPublished(10L));
    }
}
