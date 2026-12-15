package com.example.questionnaire.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.questionnaire.common.BusinessException;
import com.example.questionnaire.common.PageResult;
import com.example.questionnaire.dto.AnswerRequest;
import com.example.questionnaire.dto.SubmissionRequest;
import com.example.questionnaire.entity.AnswerItem;
import com.example.questionnaire.entity.AnswerRecord;
import com.example.questionnaire.entity.Question;
import com.example.questionnaire.entity.QuestionOption;
import com.example.questionnaire.entity.Questionnaire;
import com.example.questionnaire.enums.QuestionType;
import com.example.questionnaire.enums.QuestionnaireStatus;
import com.example.questionnaire.mapper.AnswerItemMapper;
import com.example.questionnaire.mapper.AnswerRecordMapper;
import com.example.questionnaire.mapper.QuestionMapper;
import com.example.questionnaire.mapper.QuestionOptionMapper;
import com.example.questionnaire.mapper.QuestionnaireMapper;
import com.example.questionnaire.vo.AnswerVO;
import com.example.questionnaire.vo.OptionVO;
import com.example.questionnaire.vo.SubmissionDetailVO;
import com.example.questionnaire.vo.SubmissionVO;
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
 * 提交答卷以及查询回答记录。
 */
@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper optionMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final AnswerItemMapper answerItemMapper;

    @Transactional
    public SubmissionVO submit(Long questionnaireId, SubmissionRequest request) {
        Questionnaire questionnaire = requireQuestionnaire(questionnaireId);
        Integer status = questionnaire.getStatus();
        if (status == null || status != QuestionnaireStatus.PUBLISHED.getCode()) {
            String message = status != null && status == QuestionnaireStatus.CLOSED.getCode()
                    ? "问卷已关闭，不能提交"
                    : "问卷尚未发布，不能提交";
            throw new BusinessException(400, message);
        }

        List<AnswerRequest> answers = request.getAnswers();
        if (answers == null || answers.isEmpty()) {
            throw new BusinessException(400, "答案不能为空");
        }

        List<Question> questions = findQuestions(questionnaireId);
        if (questions.isEmpty()) {
            throw new BusinessException(400, "问卷没有题目，无法提交");
        }
        Map<Long, Question> questionMap = new LinkedHashMap<>();
        for (Question question : questions) {
            questionMap.put(question.getId(), question);
        }

        Set<Long> answeredQuestionIds = new HashSet<>();
        for (AnswerRequest answer : answers) {
            if (answer == null || answer.getQuestionId() == null) {
                throw new BusinessException(400, "题目 id 不能为空");
            }
            Long questionId = answer.getQuestionId();
            if (!answeredQuestionIds.add(questionId)) {
                throw new BusinessException(400, "同一题目不能重复作答");
            }
            Question question = questionMap.get(questionId);
            if (question == null) {
                throw new BusinessException(400, "题目不属于当前问卷");
            }
            validateAnswer(question, answer);
        }

        for (Question question : questions) {
            if (Boolean.TRUE.equals(question.getRequired())
                    && !answeredQuestionIds.contains(question.getId())) {
                throw new BusinessException(400, "必答题未作答：" + question.getTitle());
            }
        }

        AnswerRecord record = new AnswerRecord();
        record.setQuestionnaireId(questionnaireId);
        record.setRespondent(StringUtils.hasText(request.getRespondent())
                ? request.getRespondent().trim() : null);
        record.setSubmittedAt(LocalDateTime.now());
        answerRecordMapper.insert(record);

        for (AnswerRequest answer : answers) {
            Question question = questionMap.get(answer.getQuestionId());
            if (QuestionType.isChoice(question.getType())) {
                List<Long> optionIds = answer.getOptionIds() == null
                        ? List.of() : answer.getOptionIds();
                for (Long optionId : optionIds) {
                    AnswerItem item = new AnswerItem();
                    item.setRecordId(record.getId());
                    item.setQuestionId(question.getId());
                    item.setOptionId(optionId);
                    answerItemMapper.insert(item);
                }
            } else {
                AnswerItem item = new AnswerItem();
                item.setRecordId(record.getId());
                item.setQuestionId(question.getId());
                item.setTextAnswer(answer.getTextAnswer().trim());
                answerItemMapper.insert(item);
            }
        }
        return toSubmissionVO(record);
    }

    public PageResult<SubmissionVO> page(Long questionnaireId, long page, long size) {
        requireQuestionnaire(questionnaireId);
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于0");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException(400, "每页条数必须在1~100之间");
        }

        LambdaQueryWrapper<AnswerRecord> wrapper = new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getQuestionnaireId, questionnaireId)
                .orderByDesc(AnswerRecord::getSubmittedAt)
                .orderByDesc(AnswerRecord::getId);
        Page<AnswerRecord> result = answerRecordMapper.selectPage(new Page<>(page, size), wrapper);
        List<SubmissionVO> records = result.getRecords().stream()
                .map(this::toSubmissionVO)
                .toList();
        return new PageResult<>(records, result.getTotal(), page, size);
    }

    public SubmissionDetailVO detail(Long recordId) {
        AnswerRecord record = answerRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException(404, "作答记录不存在");
        }
        Questionnaire questionnaire = requireQuestionnaire(record.getQuestionnaireId());
        List<AnswerItem> items = answerItemMapper.selectList(new LambdaQueryWrapper<AnswerItem>()
                .eq(AnswerItem::getRecordId, recordId)
                .orderByAsc(AnswerItem::getId));

        List<Question> questions = findQuestions(record.getQuestionnaireId());
        Map<Long, Question> questionMap = new LinkedHashMap<>();
        for (Question question : questions) {
            questionMap.put(question.getId(), question);
        }
        Map<Long, QuestionOption> optionMap = new LinkedHashMap<>();
        if (!questions.isEmpty()) {
            List<Long> questionIds = questions.stream().map(Question::getId).toList();
            List<QuestionOption> options = optionMapper.selectList(
                    new LambdaQueryWrapper<QuestionOption>()
                            .in(QuestionOption::getQuestionId, questionIds));
            for (QuestionOption option : options) {
                optionMap.put(option.getId(), option);
            }
        }

        Map<Long, AnswerVO> answerMap = new LinkedHashMap<>();
        for (AnswerItem item : items) {
            Question question = questionMap.get(item.getQuestionId());
            if (question == null) {
                continue;
            }
            AnswerVO answer = answerMap.computeIfAbsent(item.getQuestionId(), key -> {
                AnswerVO vo = new AnswerVO();
                vo.setQuestionId(question.getId());
                vo.setQuestionTitle(question.getTitle());
                vo.setType(question.getType());
                return vo;
            });
            if (item.getOptionId() != null) {
                QuestionOption option = optionMap.get(item.getOptionId());
                if (option != null) {
                    answer.getSelectedOptions().add(toOptionVO(option));
                }
            }
            if (item.getTextAnswer() != null) {
                answer.setTextAnswer(item.getTextAnswer());
            }
        }

        List<AnswerVO> answerList = new ArrayList<>();
        for (Question question : questions) {
            AnswerVO answer = answerMap.get(question.getId());
            if (answer != null) {
                answerList.add(answer);
            }
        }

        SubmissionDetailVO detail = new SubmissionDetailVO();
        detail.setId(record.getId());
        detail.setQuestionnaireId(record.getQuestionnaireId());
        detail.setQuestionnaireTitle(questionnaire.getTitle());
        detail.setRespondent(record.getRespondent());
        detail.setSubmittedAt(record.getSubmittedAt());
        detail.setAnswers(answerList);
        return detail;
    }

    private void validateAnswer(Question question, AnswerRequest answer) {
        List<Long> optionIds = answer.getOptionIds() == null ? List.of() : answer.getOptionIds();
        String textAnswer = answer.getTextAnswer();
        boolean hasText = StringUtils.hasText(textAnswer);

        switch (question.getType()) {
            case "SINGLE" -> {
                if (optionIds.size() != 1) {
                    throw new BusinessException(400, "单选题必须且只能选择一个选项");
                }
                if (hasText) {
                    throw new BusinessException(400, "单选题不能填写文本答案");
                }
                requireOptionBelongsToQuestion(question.getId(), optionIds.get(0));
            }
            case "MULTIPLE" -> {
                if (optionIds.isEmpty()) {
                    throw new BusinessException(400, "多选题至少需要选择一个选项");
                }
                if (hasText) {
                    throw new BusinessException(400, "多选题不能填写文本答案");
                }
                if (new HashSet<>(optionIds).size() != optionIds.size()) {
                    throw new BusinessException(400, "多选题不能重复选择同一选项");
                }
                for (Long optionId : optionIds) {
                    requireOptionBelongsToQuestion(question.getId(), optionId);
                }
            }
            case "TEXT" -> {
                if (!optionIds.isEmpty()) {
                    throw new BusinessException(400, "文本题不能选择选项");
                }
                if (!hasText) {
                    throw new BusinessException(400, "文本题必须填写回答");
                }
                if (textAnswer.length() > 1000) {
                    throw new BusinessException(400, "文本答案不能超过1000个字符");
                }
            }
            case "RATING" -> {
                if (!optionIds.isEmpty()) {
                    throw new BusinessException(400, "评分题不能选择选项");
                }
                if (!hasText) {
                    throw new BusinessException(400, "评分题必须填写 1~5 的整数");
                }
                try {
                    int score = Integer.parseInt(textAnswer.trim());
                    if (score < 1 || score > 5) {
                        throw new BusinessException(400, "评分题只能填写 1~5 的整数");
                    }
                } catch (NumberFormatException e) {
                    throw new BusinessException(400, "评分题只能填写 1~5 的整数");
                }
            }
            default -> throw new BusinessException(400, "题目类型不正确");
        }
    }

    private void requireOptionBelongsToQuestion(Long questionId, Long optionId) {
        if (optionId == null) {
            throw new BusinessException(400, "选项 id 不能为空");
        }
        QuestionOption option = optionMapper.selectById(optionId);
        if (option == null || !option.getQuestionId().equals(questionId)) {
            throw new BusinessException(400, "选项不存在或不属于当前题目");
        }
    }

    private Questionnaire requireQuestionnaire(Long id) {
        Questionnaire questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new BusinessException(404, "问卷不存在");
        }
        return questionnaire;
    }

    private List<Question> findQuestions(Long questionnaireId) {
        return questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .eq(Question::getQuestionnaireId, questionnaireId)
                .orderByAsc(Question::getSortOrder)
                .orderByAsc(Question::getId));
    }

    private SubmissionVO toSubmissionVO(AnswerRecord record) {
        SubmissionVO vo = new SubmissionVO();
        vo.setId(record.getId());
        vo.setQuestionnaireId(record.getQuestionnaireId());
        vo.setRespondent(record.getRespondent());
        vo.setSubmittedAt(record.getSubmittedAt());
        return vo;
    }

    private OptionVO toOptionVO(QuestionOption option) {
        OptionVO vo = new OptionVO();
        vo.setId(option.getId());
        vo.setContent(option.getContent());
        vo.setSortOrder(option.getSortOrder());
        return vo;
    }
}
