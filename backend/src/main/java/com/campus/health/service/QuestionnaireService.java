package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.dto.QuestionnaireDTO;
import com.campus.health.entity.Questionnaire;
import com.campus.health.entity.SurveyAnswer;
import com.campus.health.entity.SurveyOption;
import com.campus.health.entity.SurveyQuestion;
import com.campus.health.mapper.QuestionnaireMapper;
import com.campus.health.mapper.SurveyAnswerMapper;
import com.campus.health.mapper.SurveyOptionMapper;
import com.campus.health.mapper.SurveyQuestionMapper;
import com.campus.health.vo.QuestionVO;
import com.campus.health.vo.QuestionnaireVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 问卷调查管理（问卷 + 题目 + 选项）
 */
@Service
@RequiredArgsConstructor
public class QuestionnaireService extends ServiceImpl<QuestionnaireMapper, Questionnaire> {

    private final SurveyQuestionMapper questionMapper;
    private final SurveyOptionMapper optionMapper;
    private final SurveyAnswerMapper answerMapper;

    public Page<QuestionnaireVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<Questionnaire> wrapper = Wrappers.<Questionnaire>lambdaQuery()
                .like(StringUtils.hasText(query.getKeyword()), Questionnaire::getTitle, query.getKeyword())
                .eq(query.getStatus() != null, Questionnaire::getStatus, query.getStatus())
                .orderByDesc(Questionnaire::getCreateTime);
        Page<Questionnaire> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<QuestionnaireVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(item -> toVO(item, false)).toList());
        return result;
    }

    /** 学生端：只看已发布问卷 */
    public List<QuestionnaireVO> listPublished(Long studentId) {
        List<Questionnaire> list = list(Wrappers.<Questionnaire>lambdaQuery()
                .eq(Questionnaire::getStatus, 1)
                .orderByDesc(Questionnaire::getCreateTime));
        return list.stream().map(item -> toVO(item, false, studentId)).toList();
    }

    public QuestionnaireVO detail(Long id) {
        Questionnaire questionnaire = getById(id);
        if (questionnaire == null) {
            throw new BusinessException("问卷不存在");
        }
        return toVO(questionnaire, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveFull(QuestionnaireDTO dto) {
        if (!StringUtils.hasText(dto.getTitle())) {
            throw new BusinessException("请填写问卷标题");
        }
        Questionnaire questionnaire = new Questionnaire();
        if (dto.getId() != null) {
            questionnaire = getById(dto.getId());
            if (questionnaire == null) {
                throw new BusinessException("问卷不存在");
            }
        }
        questionnaire.setTitle(dto.getTitle());
        questionnaire.setDescription(dto.getDescription());
        questionnaire.setStartTime(dto.getStartTime());
        questionnaire.setEndTime(dto.getEndTime());
        questionnaire.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        questionnaire.setNeedAudit(dto.getNeedAudit() == null ? 1 : dto.getNeedAudit());
        saveOrUpdate(questionnaire);

        Long questionnaireId = questionnaire.getId();
        // 重建题目与选项
        List<Long> oldQuestionIds = questionMapper.selectList(Wrappers.<SurveyQuestion>lambdaQuery()
                        .eq(SurveyQuestion::getQuestionnaireId, questionnaireId))
                .stream().map(SurveyQuestion::getId).toList();
        if (!oldQuestionIds.isEmpty()) {
            optionMapper.delete(Wrappers.<SurveyOption>lambdaQuery().in(SurveyOption::getQuestionId, oldQuestionIds));
            questionMapper.deleteBatchIds(oldQuestionIds);
        }
        if (dto.getQuestions() != null) {
            int index = 1;
            for (QuestionnaireDTO.QuestionItem item : dto.getQuestions()) {
                SurveyQuestion question = new SurveyQuestion();
                question.setQuestionnaireId(questionnaireId);
                question.setTitle(item.getTitle());
                question.setType(item.getType() == null ? 1 : item.getType());
                question.setSort(item.getSort() == null ? index : item.getSort());
                question.setRequired(item.getRequired() == null ? 1 : item.getRequired());
                questionMapper.insert(question);
                index++;
                if (item.getOptions() != null && question.getType() != 3) {
                    int optionIndex = 1;
                    for (QuestionnaireDTO.OptionItem optionItem : item.getOptions()) {
                        if (!StringUtils.hasText(optionItem.getContent())) {
                            continue;
                        }
                        SurveyOption option = new SurveyOption();
                        option.setQuestionId(question.getId());
                        option.setContent(optionItem.getContent());
                        option.setSort(optionItem.getSort() == null ? optionIndex : optionItem.getSort());
                        optionMapper.insert(option);
                        optionIndex++;
                    }
                }
            }
        }
        return questionnaireId;
    }

    public void changeStatus(Long id, Integer status) {
        Questionnaire questionnaire = getById(id);
        if (questionnaire == null) {
            throw new BusinessException("问卷不存在");
        }
        Questionnaire update = new Questionnaire();
        update.setId(id);
        update.setStatus(status);
        updateById(update);
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeQuestionnaire(Long id) {
        List<Long> questionIds = questionMapper.selectList(Wrappers.<SurveyQuestion>lambdaQuery()
                        .eq(SurveyQuestion::getQuestionnaireId, id))
                .stream().map(SurveyQuestion::getId).toList();
        if (!questionIds.isEmpty()) {
            optionMapper.delete(Wrappers.<SurveyOption>lambdaQuery().in(SurveyOption::getQuestionId, questionIds));
            questionMapper.deleteBatchIds(questionIds);
        }
        answerMapper.delete(Wrappers.<SurveyAnswer>lambdaQuery().eq(SurveyAnswer::getQuestionnaireId, id));
        removeById(id);
    }

    private QuestionnaireVO toVO(Questionnaire questionnaire, boolean withQuestions) {
        return toVO(questionnaire, withQuestions, null);
    }

    private QuestionnaireVO toVO(Questionnaire questionnaire, boolean withQuestions, Long studentId) {
        QuestionnaireVO vo = new QuestionnaireVO();
        BeanUtils.copyProperties(questionnaire, vo);
        List<SurveyQuestion> questions = questionMapper.selectList(Wrappers.<SurveyQuestion>lambdaQuery()
                .eq(SurveyQuestion::getQuestionnaireId, questionnaire.getId())
                .orderByAsc(SurveyQuestion::getSort)
                .orderByAsc(SurveyQuestion::getId));
        vo.setQuestionCount(questions.size());
        vo.setAnswerCount(answerMapper.selectCount(Wrappers.<SurveyAnswer>lambdaQuery()
                .eq(SurveyAnswer::getQuestionnaireId, questionnaire.getId())));
        if (withQuestions) {
            Map<Long, List<SurveyOption>> optionMap = optionMapper.selectList(Wrappers.<SurveyOption>lambdaQuery()
                            .in(!questions.isEmpty(), SurveyOption::getQuestionId,
                                    questions.stream().map(SurveyQuestion::getId).toList())
                            .orderByAsc(SurveyOption::getSort))
                    .stream().collect(Collectors.groupingBy(SurveyOption::getQuestionId));
            List<QuestionVO> questionVOs = new ArrayList<>();
            for (SurveyQuestion question : questions) {
                QuestionVO questionVO = new QuestionVO();
                BeanUtils.copyProperties(question, questionVO);
                questionVO.setOptions(optionMap.getOrDefault(question.getId(), List.of()));
                questionVOs.add(questionVO);
            }
            vo.setQuestions(questionVOs);
        }
        if (studentId != null) {
            vo.setAnswered(answerMapper.selectCount(Wrappers.<SurveyAnswer>lambdaQuery()
                    .eq(SurveyAnswer::getQuestionnaireId, questionnaire.getId())
                    .eq(SurveyAnswer::getStudentId, studentId)) > 0);
        }
        return vo;
    }
}
