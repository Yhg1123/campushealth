package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.common.LoginUser;
import com.campus.health.dto.AuditDTO;
import com.campus.health.dto.PageQuery;
import com.campus.health.dto.SurveySubmitDTO;
import com.campus.health.entity.Questionnaire;
import com.campus.health.entity.Student;
import com.campus.health.entity.SurveyAnswer;
import com.campus.health.mapper.QuestionnaireMapper;
import com.campus.health.mapper.SurveyAnswerMapper;
import com.campus.health.vo.SurveyAnswerVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 问卷回答：学生提交、医生审核
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SurveyAnswerService extends ServiceImpl<SurveyAnswerMapper, SurveyAnswer> {

    private final QuestionnaireMapper questionnaireMapper;
    private final UserLookupService lookupService;
    private final ObjectMapper objectMapper;

    public SurveyAnswer submit(SurveySubmitDTO dto, Long studentId) {
        Questionnaire questionnaire = questionnaireMapper.selectById(dto.getQuestionnaireId());
        if (questionnaire == null) {
            throw new BusinessException("问卷不存在");
        }
        if (questionnaire.getStatus() == null || questionnaire.getStatus() != 1) {
            throw new BusinessException("该问卷未发布，暂不能作答");
        }
        long answered = count(Wrappers.<SurveyAnswer>lambdaQuery()
                .eq(SurveyAnswer::getQuestionnaireId, dto.getQuestionnaireId())
                .eq(SurveyAnswer::getStudentId, studentId));
        if (answered > 0) {
            throw new BusinessException("您已提交过该问卷");
        }
        if (dto.getAnswers() == null || dto.getAnswers().isEmpty()) {
            throw new BusinessException("请至少回答一道题目");
        }
        SurveyAnswer answer = new SurveyAnswer();
        answer.setQuestionnaireId(dto.getQuestionnaireId());
        answer.setStudentId(studentId);
        answer.setStatus(questionnaire.getNeedAudit() != null && questionnaire.getNeedAudit() == 1 ? 0 : 1);
        try {
            answer.setAnswerJson(objectMapper.writeValueAsString(dto.getAnswers()));
        } catch (Exception e) {
            throw new BusinessException("答案格式有误");
        }
        save(answer);
        return answer;
    }

    public Page<SurveyAnswerVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<SurveyAnswer> wrapper = Wrappers.<SurveyAnswer>lambdaQuery()
                .eq(query.getQuestionnaireId() != null, SurveyAnswer::getQuestionnaireId, query.getQuestionnaireId())
                .eq(query.getStudentId() != null, SurveyAnswer::getStudentId, query.getStudentId())
                .eq(query.getStatus() != null, SurveyAnswer::getStatus, query.getStatus())
                .eq(query.getDoctorId() != null, SurveyAnswer::getDoctorId, query.getDoctorId());
        if (StringUtils.hasText(query.getKeyword())) {
            List<Long> studentIds = lookupService.studentIdsByKeyword(query.getKeyword());
            if (studentIds.isEmpty()) {
                return new Page<>(query.getPageNum(), query.getPageSize(), 0);
            }
            wrapper.in(SurveyAnswer::getStudentId, studentIds);
        }
        wrapper.orderByDesc(SurveyAnswer::getCreateTime);
        Page<SurveyAnswer> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<SurveyAnswerVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    public List<SurveyAnswerVO> listOfStudent(Long studentId) {
        return toVOList(list(Wrappers.<SurveyAnswer>lambdaQuery()
                .eq(SurveyAnswer::getStudentId, studentId)
                .orderByDesc(SurveyAnswer::getCreateTime)));
    }

    public void audit(AuditDTO dto, LoginUser user) {
        SurveyAnswer answer = getById(dto.getId());
        if (answer == null) {
            throw new BusinessException("回答记录不存在");
        }
        SurveyAnswer update = new SurveyAnswer();
        update.setId(dto.getId());
        update.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        update.setAuditRemark(dto.getAuditRemark());
        update.setAuditTime(LocalDateTime.now());
        if ("DOCTOR".equals(user.getRole())) {
            update.setDoctorId(user.getId());
        }
        updateById(update);
    }

    public static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待审核";
            case 1 -> "已通过";
            case 2 -> "已驳回";
            default -> "未知";
        };
    }

    private List<SurveyAnswerVO> toVOList(List<SurveyAnswer> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Student> students = lookupService.studentMap(list.stream().map(SurveyAnswer::getStudentId).toList());
        Map<Long, String> titles = questionnaireMapper.selectBatchIds(
                        list.stream().map(SurveyAnswer::getQuestionnaireId).distinct().toList())
                .stream().collect(Collectors.toMap(Questionnaire::getId, Questionnaire::getTitle, (a, b) -> a));
        return list.stream().map(item -> {
            SurveyAnswerVO vo = new SurveyAnswerVO();
            BeanUtils.copyProperties(item, vo);
            Student student = students.get(item.getStudentId());
            if (student != null) {
                vo.setStudentName(student.getName());
                vo.setStudentNo(student.getStudentNo());
                vo.setCollege(student.getCollege());
            }
            vo.setQuestionnaireTitle(titles.get(item.getQuestionnaireId()));
            vo.setStatusText(statusText(item.getStatus()));
            vo.setDetails(parseDetails(item.getAnswerJson()));
            return vo;
        }).toList();
    }

    private List<SurveyAnswerVO.AnswerDetail> parseDetails(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<SurveySubmitDTO.AnswerItem> items = objectMapper.readValue(json,
                    new TypeReference<List<SurveySubmitDTO.AnswerItem>>() {
                    });
            return items.stream().map(item -> {
                SurveyAnswerVO.AnswerDetail detail = new SurveyAnswerVO.AnswerDetail();
                detail.setQuestionId(item.getQuestionId());
                detail.setTitle(item.getTitle());
                detail.setAnswer(item.getAnswer());
                return detail;
            }).toList();
        } catch (Exception e) {
            log.warn("解析问卷答案失败: {}", e.getMessage());
            return List.of();
        }
    }
}
