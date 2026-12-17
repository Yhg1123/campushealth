package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.common.UserContext;
import com.campus.health.dto.AuditDTO;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.CheckupAppointment;
import com.campus.health.entity.Student;
import com.campus.health.mapper.CheckupAppointmentMapper;
import com.campus.health.vo.AppointmentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 体检预约管理
 */
@Service
@RequiredArgsConstructor
public class AppointmentService extends ServiceImpl<CheckupAppointmentMapper, CheckupAppointment> {

    private final UserLookupService lookupService;

    public Page<AppointmentVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<CheckupAppointment> wrapper = Wrappers.<CheckupAppointment>lambdaQuery()
                .eq(query.getStudentId() != null, CheckupAppointment::getStudentId, query.getStudentId())
                .eq(query.getStatus() != null, CheckupAppointment::getStatus, query.getStatus());
        if (StringUtils.hasText(query.getKeyword())) {
            List<Long> studentIds = lookupService.studentIdsByKeyword(query.getKeyword());
            if (studentIds.isEmpty()) {
                return emptyPage(query);
            }
            wrapper.in(CheckupAppointment::getStudentId, studentIds);
        }
        wrapper.orderByDesc(CheckupAppointment::getCreateTime);
        Page<CheckupAppointment> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<AppointmentVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    public void create(CheckupAppointment appointment) {
        if (appointment.getCheckupTypeId() == null) {
            throw new BusinessException("请选择体检类型");
        }
        if (appointment.getAppointmentDate() == null) {
            throw new BusinessException("请选择预约日期");
        }
        if (appointment.getAppointmentDate().isBefore(LocalDate.now())) {
            throw new BusinessException("预约日期不能早于今天");
        }
        long exists = count(Wrappers.<CheckupAppointment>lambdaQuery()
                .eq(CheckupAppointment::getStudentId, appointment.getStudentId())
                .eq(CheckupAppointment::getAppointmentDate, appointment.getAppointmentDate())
                .in(CheckupAppointment::getStatus, List.of(0, 1)));
        if (exists > 0) {
            throw new BusinessException("当天已有体检预约，请勿重复提交");
        }
        appointment.setStatus(0);
        appointment.setDoctorId(null);
        appointment.setAuditRemark(null);
        save(appointment);
    }

    public void cancel(Long id) {
        CheckupAppointment appointment = getById(id);
        if (appointment == null) {
            throw new BusinessException("预约记录不存在");
        }
        if (appointment.getStatus() != null && (appointment.getStatus() == 3 || appointment.getStatus() == 4)) {
            throw new BusinessException("该预约已完成或已取消，无法操作");
        }
        CheckupAppointment update = new CheckupAppointment();
        update.setId(id);
        update.setStatus(4);
        updateById(update);
    }

    /** 管理员 / 医生审核预约 */
    public void audit(AuditDTO dto) {
        CheckupAppointment appointment = getById(dto.getId());
        if (appointment == null) {
            throw new BusinessException("预约记录不存在");
        }
        Integer target = dto.getStatus() == null ? 1 : dto.getStatus();
        CheckupAppointment update = new CheckupAppointment();
        update.setId(dto.getId());
        update.setStatus(target);
        update.setAuditRemark(dto.getAuditRemark());
        if ("DOCTOR".equals(UserContext.role())) {
            update.setDoctorId(UserContext.userId());
        }
        updateById(update);
    }

    private Page<AppointmentVO> emptyPage(PageQuery query) {
        return new Page<>(query.getPageNum(), query.getPageSize(), 0);
    }

    private List<AppointmentVO> toVOList(List<CheckupAppointment> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Student> students = lookupService.studentMap(list.stream().map(CheckupAppointment::getStudentId).toList());
        Map<Long, String> types = lookupService.checkupTypeNameMap(list.stream().map(CheckupAppointment::getCheckupTypeId).toList());
        Map<Long, String> hospitals = lookupService.hospitalNameMap(list.stream().map(CheckupAppointment::getHospitalId).toList());
        return list.stream().map(item -> {
            AppointmentVO vo = new AppointmentVO();
            BeanUtils.copyProperties(item, vo);
            Student student = students.get(item.getStudentId());
            if (student != null) {
                vo.setStudentName(student.getName());
                vo.setStudentNo(student.getStudentNo());
                vo.setCollege(student.getCollege());
            }
            vo.setCheckupTypeName(types.get(item.getCheckupTypeId()));
            vo.setHospitalName(hospitals.get(item.getHospitalId()));
            vo.setStatusText(statusText(item.getStatus()));
            return vo;
        }).toList();
    }

    public static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待审核";
            case 1 -> "已通过";
            case 2 -> "已驳回";
            case 3 -> "已完成";
            case 4 -> "已取消";
            default -> "未知";
        };
    }
}
