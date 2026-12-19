package com.example.questionnaire;

import com.example.questionnaire.entity.Questionnaire;
import com.example.questionnaire.enums.QuestionnaireStatus;
import com.example.questionnaire.mapper.QuestionMapper;
import com.example.questionnaire.mapper.QuestionOptionMapper;
import com.example.questionnaire.mapper.QuestionnaireMapper;
import com.example.questionnaire.service.QuestionnaireCacheService;
import com.example.questionnaire.service.QuestionnaireService;
import com.example.questionnaire.vo.QuestionnaireDetailVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 作业二单元测试：已发布问卷命中缓存时不再查询题目表。
 */
@ExtendWith(MockitoExtension.class)
class QuestionnairePublishedCacheTest {

    @Mock
    private QuestionnaireMapper questionnaireMapper;
    @Mock
    private QuestionMapper questionMapper;
    @Mock
    private QuestionOptionMapper optionMapper;
    @Mock
    private QuestionnaireCacheService cache;

    @Test
    void shouldReturnCachedPublishedDetailWithoutQueryingQuestions() {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setId(12L);
        questionnaire.setStatus(QuestionnaireStatus.PUBLISHED.getCode());
        when(questionnaireMapper.selectById(12L)).thenReturn(questionnaire);

        QuestionnaireDetailVO cached = new QuestionnaireDetailVO();
        cached.setId(12L);
        cached.setTitle("缓存中的问卷");
        when(cache.getPublished(12L)).thenReturn(cached);

        QuestionnaireService service = new QuestionnaireService(
                questionnaireMapper, questionMapper, optionMapper, cache);

        QuestionnaireDetailVO result = service.publishedDetail(12L);

        assertEquals("缓存中的问卷", result.getTitle());
        verify(questionMapper, never()).selectList(org.mockito.ArgumentMatchers.any());
        verify(cache, never()).putPublished(anyLong(), org.mockito.ArgumentMatchers.any());
    }
}
