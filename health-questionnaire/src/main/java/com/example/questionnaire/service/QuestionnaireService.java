package com.example.questionnaire.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.questionnaire.common.BusinessException;
import com.example.questionnaire.common.PageResult;
import com.example.questionnaire.dto.OptionRequest;
import com.example.questionnaire.dto.QuestionRequest;
import com.example.questionnaire.dto.QuestionnaireCreateRequest;
import com.example.questionnaire.dto.QuestionnaireUpdateRequest;
import com.example.questionnaire.entity.Question;
import com.example.questionnaire.entity.QuestionOption;
import com.example.questionnaire.entity.Questionnaire;
import com.example.questionnaire.enums.QuestionType;
import com.example.questionnaire.enums.QuestionnaireStatus;
import com.example.questionnaire.mapper.QuestionMapper;
import com.example.questionnaire.mapper.QuestionOptionMapper;
import com.example.questionnaire.mapper.QuestionnaireMapper;
import com.example.questionnaire.vo.OptionVO;
import com.example.questionnaire.vo.QuestionVO;
import com.example.questionnaire.vo.QuestionnaireDetailVO;
import com.example.questionnaire.vo.QuestionnaireSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 问卷、题目、选项的增删改查与状态流转。
 */
@Service
@RequiredArgsConstructor
public class QuestionnaireService {

    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper optionMapper;
    private final QuestionnaireCacheService cache;

    // ==================== 问卷 ====================

    @Transactional
    public Long create(QuestionnaireCreateRequest request) {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setTitle(request.getTitle().trim());
        questionnaire.setDescription(request.getDescription());
        questionnaire.setStatus(QuestionnaireStatus.DRAFT.getCode());
        LocalDateTime now = LocalDateTime.now();
        questionnaire.setCreatedAt(now);
        questionnaire.setUpdatedAt(now);
        questionnaireMapper.insert(questionnaire);

        List<QuestionRequest> questions = request.getQuestions();
        if (questions != null && !questions.isEmpty()) {
            for (int i = 0; i < questions.size(); i++) {
                saveQuestion(questionnaire.getId(), questions.get(i), i + 1);
            }
        }
        return questionnaire.getId();
    }

    public PageResult<QuestionnaireSummaryVO> page(long page, long size, Integer status, String keyword) {
        validatePage(page, size);
        if (status != null && !QuestionnaireStatus.isValidCode(status)) {
            throw new BusinessException(400, "状态只能是 0、1、2");
        }

        LambdaQueryWrapper<Questionnaire> wrapper = new LambdaQueryWrapper<Questionnaire>()
                .eq(status != null, Questionnaire::getStatus, status)
                .like(StringUtils.hasText(keyword), Questionnaire::getTitle,
                        keyword == null ? null : keyword.trim())
                .orderByDesc(Questionnaire::getCreatedAt)
                .orderByDesc(Questionnaire::getId);

        Page<Questionnaire> result = questionnaireMapper.selectPage(new Page<>(page, size), wrapper);
        List<QuestionnaireSummaryVO> records = result.getRecords().stream()
                .map(this::toSummaryVO)
                .toList();
        return new PageResult<>(records, result.getTotal(), page, size);
    }

    public QuestionnaireDetailVO detail(Long id) {
        Questionnaire questionnaire = requireQuestionnaire(id);
        return toDetailVO(questionnaire);
    }

    /**
     * 已发布问卷详情：先读 Redis，未命中再查 MySQL 并回填缓存。
     * 草稿/已关闭问卷不读缓存，避免管理员看到旧数据。
     */
    public QuestionnaireDetailVO publishedDetail(Long id) {
        Questionnaire questionnaire = requireQuestionnaire(id);
        if (questionnaire.getStatus() == null
                || questionnaire.getStatus() != QuestionnaireStatus.PUBLISHED.getCode()) {
            throw new BusinessException(400, "只有已发布问卷可以按缓存详情读取");
        }
        QuestionnaireDetailVO cached = cache.getPublished(id);
        if (cached != null) {
            return cached;
        }
        QuestionnaireDetailVO detail = toDetailVO(questionnaire);
        cache.putPublished(id, detail);
        return detail;
    }

    @Transactional
    public QuestionnaireDetailVO update(Long id, QuestionnaireUpdateRequest request) {
        Questionnaire questionnaire = requireQuestionnaire(id);
        if (questionnaire.getStatus() != null
                && questionnaire.getStatus() == QuestionnaireStatus.CLOSED.getCode()) {
            throw new BusinessException(400, "已关闭的问卷不能修改");
        }
        questionnaire.setTitle(request.getTitle().trim());
        questionnaire.setDescription(request.getDescription());
        questionnaire.setUpdatedAt(LocalDateTime.now());
        questionnaireMapper.updateById(questionnaire);
        cache.evict(id);
        return toDetailVO(questionnaire);
    }

    @Transactional
    public QuestionnaireDetailVO updateStatus(Long id, Integer targetStatus) {
        Questionnaire questionnaire = requireQuestionnaire(id);
        if (!QuestionnaireStatus.isValidCode(targetStatus)) {
            throw new BusinessException(400, "状态只能是 0、1、2");
        }
        Integer current = questionnaire.getStatus();
        if (current != null && current.intValue() == targetStatus) {
            return toDetailVO(questionnaire);
        }

        int currentCode = current == null ? -1 : current;
        boolean allowed = currentCode == QuestionnaireStatus.DRAFT.getCode()
                && targetStatus == QuestionnaireStatus.PUBLISHED.getCode()
                || currentCode == QuestionnaireStatus.PUBLISHED.getCode()
                && targetStatus == QuestionnaireStatus.CLOSED.getCode();
        if (!allowed) {
            throw new BusinessException(400, "不支持的状态变更："
                    + QuestionnaireStatus.textOf(current)
                    + " -> " + QuestionnaireStatus.textOf(targetStatus));
        }

        if (targetStatus == QuestionnaireStatus.PUBLISHED.getCode()) {
            validateBeforePublish(id);
        }

        questionnaire.setStatus(targetStatus);
        questionnaire.setUpdatedAt(LocalDateTime.now());
        questionnaireMapper.updateById(questionnaire);
        cache.evict(id);
        return toDetailVO(questionnaire);
    }

    /**
     * 只有草稿问卷可以删除；删除时级联清理题目和选项。
     */
    @Transactional
    public void delete(Long id) {
        Questionnaire questionnaire = requireQuestionnaire(id);
        if (questionnaire.getStatus() == null
                || questionnaire.getStatus() != QuestionnaireStatus.DRAFT.getCode()) {
            throw new BusinessException(400, "只有草稿状态的问卷可以删除");
        }
        List<Question> questions = findQuestions(id);
        if (!questions.isEmpty()) {
            List<Long> questionIds = questions.stream().map(Question::getId).toList();
            optionMapper.delete(new LambdaQueryWrapper<QuestionOption>()
                    .in(QuestionOption::getQuestionId, questionIds));
            questionMapper.delete(new LambdaQueryWrapper<Question>()
                    .in(Question::getId, questionIds));
        }
        questionnaireMapper.deleteById(id);
        cache.evict(id);
    }

    // ==================== 题目 ====================

    public List<QuestionVO> listQuestions(Long questionnaireId) {
        requireQuestionnaire(questionnaireId);
        List<Question> questions = findQuestions(questionnaireId);
        Map<Long, List<OptionVO>> optionMap = loadOptionVOMap(questions);
        return questions.stream()
                .map(question -> toQuestionVO(question, optionMap.getOrDefault(question.getId(), List.of())))
                .toList();
    }

    public QuestionVO getQuestion(Long questionnaireId, Long questionId) {
        requireQuestionnaire(questionnaireId);
        Question question = requireQuestion(questionnaireId, questionId);
        return toQuestionVO(question, loadOptionVOs(questionId));
    }

    @Transactional
    public QuestionVO addQuestion(Long questionnaireId, QuestionRequest request) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        requireDraft(questionnaire);
        int nextSort = findQuestions(questionnaireId).stream()
                .map(Question::getSortOrder)
                .filter(value -> value != null)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;
        Question question = saveQuestion(questionnaireId, request, nextSort);
        return getQuestion(questionnaireId, question.getId());
    }

    /**
     * 更新题目基础信息，并用请求中的 options 整体替换原有选项。
     * 只有草稿问卷可以修改题目结构。
     */
    @Transactional
    public QuestionVO updateQuestion(Long questionnaireId, Long questionId, QuestionRequest request) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        requireDraft(questionnaire);
        Question question = requireQuestion(questionnaireId, questionId);
        validateQuestionRequest(request);

        question.setType(request.getType());
        question.setTitle(request.getTitle().trim());
        question.setRequired(Boolean.TRUE.equals(request.getRequired()));
        if (request.getSortOrder() != null) {
            question.setSortOrder(request.getSortOrder());
        }
        questionMapper.updateById(question);

        optionMapper.delete(new LambdaQueryWrapper<QuestionOption>()
                .eq(QuestionOption::getQuestionId, questionId));
        List<OptionRequest> options = request.getOptions() == null ? List.of() : request.getOptions();
        for (int i = 0; i < options.size(); i++) {
            saveOption(questionId, options.get(i), i + 1);
        }
        return getQuestion(questionnaireId, questionId);
    }

    @Transactional
    public void deleteQuestion(Long questionnaireId, Long questionId) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        requireDraft(questionnaire);
        requireQuestion(questionnaireId, questionId);
        optionMapper.delete(new LambdaQueryWrapper<QuestionOption>()
                .eq(QuestionOption::getQuestionId, questionId));
        questionMapper.deleteById(questionId);
    }

    // ==================== 选项 ====================

    public List<OptionVO> listOptions(Long questionnaireId, Long questionId) {
        requireQuestionnaire(questionnaireId);
        requireQuestion(questionnaireId, questionId);
        return loadOptionVOs(questionId);
    }

    @Transactional
    public OptionVO addOption(Long questionnaireId, Long questionId, OptionRequest request) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        requireDraft(questionnaire);
        Question question = requireQuestion(questionnaireId, questionId);
        requireChoiceQuestion(question);

        String content = requireOptionContent(request);
        validateOptionContent(questionId, content, null);
        int nextSort = loadOptionEntities(questionId).stream()
                .map(QuestionOption::getSortOrder)
                .filter(value -> value != null)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;

        QuestionOption option = new QuestionOption();
        option.setQuestionId(questionId);
        option.setContent(content);
        option.setSortOrder(request.getSortOrder() == null ? nextSort : request.getSortOrder());
        optionMapper.insert(option);
        return toOptionVO(option);
    }

    @Transactional
    public OptionVO updateOption(Long questionnaireId, Long questionId, Long optionId,
                                 OptionRequest request) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        requireDraft(questionnaire);
        Question question = requireQuestion(questionnaireId, questionId);
        requireChoiceQuestion(question);

        QuestionOption option = requireOption(questionId, optionId);
        String content = requireOptionContent(request);
        validateOptionContent(questionId, content, optionId);
        option.setContent(content);
        if (request.getSortOrder() != null) {
            option.setSortOrder(request.getSortOrder());
        }
        optionMapper.updateById(option);
        return toOptionVO(option);
    }

    @Transactional
    public void deleteOption(Long questionnaireId, Long questionId, Long optionId) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        requireDraft(questionnaire);
        Question question = requireQuestion(questionnaireId, questionId);
        requireChoiceQuestion(question);

        requireOption(questionId, optionId);
        Long optionCount = optionMapper.selectCount(new LambdaQueryWrapper<QuestionOption>()
                .eq(QuestionOption::getQuestionId, questionId));
        if (optionCount != null && optionCount <= 2) {
            throw new BusinessException(400, "选择题至少需要保留两个选项");
        }
        optionMapper.deleteById(optionId);
    }

    // ==================== 内部方法 ====================

    private void validateBeforePublish(Long questionnaireId) {
        List<Question> questions = findQuestions(questionnaireId);
        if (questions.isEmpty()) {
            throw new BusinessException(400, "发布前至少需要一道题目");
        }
        for (Question question : questions) {
            Long optionCount = optionMapper.selectCount(new LambdaQueryWrapper<QuestionOption>()
                    .eq(QuestionOption::getQuestionId, question.getId()));
            long count = optionCount == null ? 0 : optionCount;
            if (QuestionType.isChoice(question.getType()) && count < 2) {
                throw new BusinessException(400, "题目【" + question.getTitle() + "】至少需要两个选项");
            }
            if (!QuestionType.isChoice(question.getType()) && count > 0) {
                throw new BusinessException(400, "题目【" + question.getTitle() + "】不应包含选项");
            }
        }
    }

    private Question saveQuestion(Long questionnaireId, QuestionRequest request, int defaultSort) {
        validateQuestionRequest(request);
        Question question = new Question();
        question.setQuestionnaireId(questionnaireId);
        question.setType(request.getType());
        question.setTitle(request.getTitle().trim());
        question.setRequired(Boolean.TRUE.equals(request.getRequired()));
        question.setSortOrder(request.getSortOrder() == null ? defaultSort : request.getSortOrder());
        questionMapper.insert(question);

        List<OptionRequest> options = request.getOptions() == null ? List.of() : request.getOptions();
        for (int i = 0; i < options.size(); i++) {
            saveOption(question.getId(), options.get(i), i + 1);
        }
        return question;
    }

    private void validateQuestionRequest(QuestionRequest request) {
        if (request == null || !QuestionType.isValid(request.getType())) {
            throw new BusinessException(400, "题型只能是 SINGLE、MULTIPLE、TEXT、RATING");
        }
        if (!StringUtils.hasText(request.getTitle())) {
            throw new BusinessException(400, "题目内容不能为空");
        }
        List<OptionRequest> options = request.getOptions() == null ? List.of() : request.getOptions();
        if (QuestionType.isChoice(request.getType())) {
            if (options.size() < 2) {
                throw new BusinessException(400, "选择题至少需要两个选项");
            }
            Set<String> contents = new HashSet<>();
            for (OptionRequest option : options) {
                if (option == null || !StringUtils.hasText(option.getContent())) {
                    throw new BusinessException(400, "选项内容不能为空");
                }
                String content = option.getContent().trim();
                if (!contents.add(content)) {
                    throw new BusinessException(400, "同一题目下选项内容不能重复");
                }
            }
        } else if (!options.isEmpty()) {
            throw new BusinessException(400, "只有单选题和多选题可以设置选项");
        }
    }

    private QuestionOption saveOption(Long questionId, OptionRequest request, int defaultSort) {
        String content = requireOptionContent(request);
        QuestionOption option = new QuestionOption();
        option.setQuestionId(questionId);
        option.setContent(content);
        option.setSortOrder(request.getSortOrder() == null ? defaultSort : request.getSortOrder());
        optionMapper.insert(option);
        return option;
    }

    private QuestionOption requireOption(Long questionId, Long optionId) {
        QuestionOption option = optionMapper.selectById(optionId);
        if (option == null || !option.getQuestionId().equals(questionId)) {
            throw new BusinessException(404, "选项不存在");
        }
        return option;
    }

    private void validateOptionContent(Long questionId, String content, Long excludeOptionId) {
        Long count = optionMapper.selectCount(new LambdaQueryWrapper<QuestionOption>()
                .eq(QuestionOption::getQuestionId, questionId)
                .eq(QuestionOption::getContent, content)
                .ne(excludeOptionId != null, QuestionOption::getId, excludeOptionId));
        if (count != null && count > 0) {
            throw new BusinessException(400, "同一题目下选项内容不能重复");
        }
    }

    private String requireOptionContent(OptionRequest request) {
        if (request == null || !StringUtils.hasText(request.getContent())) {
            throw new BusinessException(400, "选项内容不能为空");
        }
        return request.getContent().trim();
    }

    private void requireChoiceQuestion(Question question) {
        if (!QuestionType.isChoice(question.getType())) {
            throw new BusinessException(400, "只有单选题和多选题可以维护选项");
        }
    }

    private Question requireQuestion(Long questionnaireId, Long questionId) {
        Question question = questionMapper.selectById(questionId);
        if (question == null || !question.getQuestionnaireId().equals(questionnaireId)) {
            throw new BusinessException(404, "题目不存在");
        }
        return question;
    }

    private Questionnaire requireQuestionnaire(Long id) {
        Questionnaire questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new BusinessException(404, "问卷不存在");
        }
        return questionnaire;
    }

    private void requireDraft(Questionnaire questionnaire) {
        if (questionnaire.getStatus() == null
                || questionnaire.getStatus() != QuestionnaireStatus.DRAFT.getCode()) {
            throw new BusinessException(400, "只有草稿状态的问卷可以修改题目和选项");
        }
    }

    private List<Question> findQuestions(Long questionnaireId) {
        return questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .eq(Question::getQuestionnaireId, questionnaireId)
                .orderByAsc(Question::getSortOrder)
                .orderByAsc(Question::getId));
    }

    private List<QuestionOption> loadOptionEntities(Long questionId) {
        return optionMapper.selectList(new LambdaQueryWrapper<QuestionOption>()
                .eq(QuestionOption::getQuestionId, questionId)
                .orderByAsc(QuestionOption::getSortOrder)
                .orderByAsc(QuestionOption::getId));
    }

    private List<OptionVO> loadOptionVOs(Long questionId) {
        return loadOptionEntities(questionId).stream().map(this::toOptionVO).toList();
    }

    private Map<Long, List<OptionVO>> loadOptionVOMap(List<Question> questions) {
        Map<Long, List<OptionVO>> optionMap = new LinkedHashMap<>();
        if (questions.isEmpty()) {
            return optionMap;
        }
        List<Long> questionIds = questions.stream().map(Question::getId).toList();
        List<QuestionOption> options = optionMapper.selectList(new LambdaQueryWrapper<QuestionOption>()
                .in(QuestionOption::getQuestionId, questionIds)
                .orderByAsc(QuestionOption::getSortOrder)
                .orderByAsc(QuestionOption::getId));
        for (QuestionOption option : options) {
            optionMap.computeIfAbsent(option.getQuestionId(), key -> new ArrayList<>())
                    .add(toOptionVO(option));
        }
        return optionMap;
    }

    private QuestionnaireDetailVO toDetailVO(Questionnaire questionnaire) {
        QuestionnaireDetailVO vo = new QuestionnaireDetailVO();
        vo.setId(questionnaire.getId());
        vo.setTitle(questionnaire.getTitle());
        vo.setDescription(questionnaire.getDescription());
        vo.setStatus(questionnaire.getStatus());
        vo.setStatusText(QuestionnaireStatus.textOf(questionnaire.getStatus()));
        vo.setCreatedAt(questionnaire.getCreatedAt());
        vo.setUpdatedAt(questionnaire.getUpdatedAt());

        List<Question> questions = findQuestions(questionnaire.getId());
        Map<Long, List<OptionVO>> optionMap = loadOptionVOMap(questions);
        vo.setQuestions(questions.stream()
                .map(question -> toQuestionVO(question, optionMap.getOrDefault(question.getId(), List.of())))
                .toList());
        return vo;
    }

    private QuestionnaireSummaryVO toSummaryVO(Questionnaire questionnaire) {
        QuestionnaireSummaryVO vo = new QuestionnaireSummaryVO();
        vo.setId(questionnaire.getId());
        vo.setTitle(questionnaire.getTitle());
        vo.setDescription(questionnaire.getDescription());
        vo.setStatus(questionnaire.getStatus());
        vo.setStatusText(QuestionnaireStatus.textOf(questionnaire.getStatus()));
        vo.setCreatedAt(questionnaire.getCreatedAt());
        vo.setUpdatedAt(questionnaire.getUpdatedAt());
        return vo;
    }

    private QuestionVO toQuestionVO(Question question, List<OptionVO> options) {
        QuestionVO vo = new QuestionVO();
        vo.setId(question.getId());
        vo.setType(question.getType());
        vo.setTitle(question.getTitle());
        vo.setRequired(question.getRequired());
        vo.setSortOrder(question.getSortOrder());
        vo.setOptions(options);
        return vo;
    }

    private OptionVO toOptionVO(QuestionOption option) {
        OptionVO vo = new OptionVO();
        vo.setId(option.getId());
        vo.setContent(option.getContent());
        vo.setSortOrder(option.getSortOrder());
        return vo;
    }

    private void validatePage(long page, long size) {
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于0");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException(400, "每页条数必须在1~100之间");
        }
    }
}
