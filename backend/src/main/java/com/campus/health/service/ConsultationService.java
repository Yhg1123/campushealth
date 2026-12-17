package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.common.LoginUser;
import com.campus.health.common.RoleConst;
import com.campus.health.dto.ConsultationDTO;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Consultation;
import com.campus.health.entity.ConsultationMessage;
import com.campus.health.entity.Doctor;
import com.campus.health.entity.Student;
import com.campus.health.mapper.ConsultationMapper;
import com.campus.health.mapper.ConsultationMessageMapper;
import com.campus.health.vo.ConsultationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 健康问诊 / 病历问诊
 */
@Service
@RequiredArgsConstructor
public class ConsultationService extends ServiceImpl<ConsultationMapper, Consultation> {

    private final ConsultationMessageMapper messageMapper;
    private final UserLookupService lookupService;

    @Transactional(rollbackFor = Exception.class)
    public Consultation create(ConsultationDTO dto, Long studentId, String studentName) {
        Consultation consultation = new Consultation();
        consultation.setStudentId(studentId);
        consultation.setDoctorId(dto.getDoctorId());
        consultation.setTitle(dto.getTitle());
        consultation.setContent(dto.getContent());
        consultation.setImages(dto.getImages());
        consultation.setSeverity(StringUtils.hasText(dto.getSeverity()) ? dto.getSeverity() : "普通");
        consultation.setStatus(dto.getDoctorId() != null ? 1 : 0);
        save(consultation);

        ConsultationMessage message = new ConsultationMessage();
        message.setConsultationId(consultation.getId());
        message.setSenderType(RoleConst.STUDENT);
        message.setSenderId(studentId);
        message.setSenderName(studentName);
        message.setContent(dto.getContent());
        message.setDiagnosisFlag(0);
        messageMapper.insert(message);
        return consultation;
    }

    /**
     * 分页查询
     *
     * @param doctorScopeId 医生视角：只返回自己接诊的 + 待接诊的（null 表示不做该限制）
     */
    public Page<ConsultationVO> pageQuery(PageQuery query, Long doctorScopeId) {
        LambdaQueryWrapper<Consultation> wrapper = Wrappers.<Consultation>lambdaQuery()
                .eq(query.getStudentId() != null, Consultation::getStudentId, query.getStudentId())
                .eq(query.getDoctorId() != null, Consultation::getDoctorId, query.getDoctorId())
                .eq(query.getStatus() != null, Consultation::getStatus, query.getStatus());
        if (doctorScopeId != null) {
            wrapper.and(w -> w.eq(Consultation::getDoctorId, doctorScopeId)
                    .or().eq(Consultation::getStatus, 0)
                    .or().isNull(Consultation::getDoctorId));
        }
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(Consultation::getTitle, query.getKeyword())
                    .or().like(Consultation::getContent, query.getKeyword()));
        }
        wrapper.orderByDesc(Consultation::getCreateTime);
        Page<Consultation> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<ConsultationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    public ConsultationVO detail(Long id) {
        Consultation consultation = getById(id);
        if (consultation == null) {
            throw new BusinessException("问诊记录不存在");
        }
        return toVOList(List.of(consultation)).get(0);
    }

    public List<ConsultationMessage> messages(Long consultationId) {
        return messageMapper.selectList(Wrappers.<ConsultationMessage>lambdaQuery()
                .eq(ConsultationMessage::getConsultationId, consultationId)
                .orderByAsc(ConsultationMessage::getCreateTime)
                .orderByAsc(ConsultationMessage::getId));
    }

    /** 医生接诊 */
    public void accept(Long id, Long doctorId) {
        Consultation consultation = getById(id);
        if (consultation == null) {
            throw new BusinessException("问诊记录不存在");
        }
        if (consultation.getStatus() != null && consultation.getStatus() == 2) {
            throw new BusinessException("该问诊已完成");
        }
        if (consultation.getDoctorId() != null && !consultation.getDoctorId().equals(doctorId)) {
            throw new BusinessException("该问诊已由其他医生接诊");
        }
        Consultation update = new Consultation();
        update.setId(id);
        update.setDoctorId(doctorId);
        update.setStatus(1);
        updateById(update);
    }

    /** 医生回复 / 病历问诊 */
    @Transactional(rollbackFor = Exception.class)
    public void reply(ConsultationDTO dto, LoginUser user) {
        Consultation consultation = getById(dto.getId());
        if (consultation == null) {
            throw new BusinessException("问诊记录不存在");
        }
        if (consultation.getStatus() != null && consultation.getStatus() == 2) {
            throw new BusinessException("该问诊已结束，无法继续回复");
        }
        if (consultation.getDoctorId() != null && !consultation.getDoctorId().equals(user.getId())) {
            throw new BusinessException("该问诊已由其他医生接诊，你无法回复");
        }
        ConsultationMessage message = new ConsultationMessage();
        message.setConsultationId(dto.getId());
        message.setSenderType(RoleConst.DOCTOR);
        message.setSenderId(user.getId());
        message.setSenderName(user.getName());
        message.setContent(dto.getReplyContent());
        message.setDiagnosisFlag(StringUtils.hasText(dto.getDiagnosis()) ? 1 : 0);
        messageMapper.insert(message);

        Consultation update = new Consultation();
        update.setId(dto.getId());
        update.setDoctorId(user.getId());
        update.setStatus(1);
        if (StringUtils.hasText(dto.getDiagnosis())) {
            update.setDiagnosis(dto.getDiagnosis());
        }
        updateById(update);
    }

    /** 结束问诊并写入诊断结论 */
    public void finish(Long id, String diagnosis) {
        Consultation consultation = getById(id);
        if (consultation == null) {
            throw new BusinessException("问诊记录不存在");
        }
        if (consultation.getStatus() != null && consultation.getStatus() == 2) {
            throw new BusinessException("该问诊已结束");
        }
        String conclusion = StringUtils.hasText(diagnosis) ? diagnosis : consultation.getDiagnosis();
        if (!StringUtils.hasText(conclusion)) {
            throw new BusinessException("结束问诊前请填写诊断结论");
        }
        Consultation update = new Consultation();
        update.setId(id);
        update.setStatus(2);
        update.setDiagnosis(conclusion);
        updateById(update);
    }

    public void remove(Long id) {
        removeById(id);
        messageMapper.delete(Wrappers.<ConsultationMessage>lambdaQuery()
                .eq(ConsultationMessage::getConsultationId, id));
    }

    public static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待接诊";
            case 1 -> "问诊中";
            case 2 -> "已完成";
            case 3 -> "已取消";
            default -> "未知";
        };
    }

    private List<ConsultationVO> toVOList(List<Consultation> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Student> students = lookupService.studentMap(list.stream().map(Consultation::getStudentId).toList());
        Map<Long, Doctor> doctors = lookupService.doctorMap(list.stream().map(Consultation::getDoctorId).toList());
        return list.stream().map(item -> {
            ConsultationVO vo = new ConsultationVO();
            BeanUtils.copyProperties(item, vo);
            Student student = students.get(item.getStudentId());
            if (student != null) {
                vo.setStudentName(student.getName());
                vo.setStudentNo(student.getStudentNo());
                vo.setCollege(student.getCollege());
                vo.setGender(student.getGender());
            }
            Doctor doctor = doctors.get(item.getDoctorId());
            if (doctor != null) {
                vo.setDoctorName(doctor.getName());
                vo.setDoctorTitle(doctor.getTitle());
            }
            vo.setStatusText(statusText(item.getStatus()));
            return vo;
        }).toList();
    }
}
