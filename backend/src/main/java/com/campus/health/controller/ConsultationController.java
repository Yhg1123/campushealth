package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.ConsultationDTO;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Consultation;
import com.campus.health.entity.ConsultationMessage;
import com.campus.health.service.ConsultationService;
import com.campus.health.vo.ConsultationVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 健康问诊 / 病历问诊
 */
@RestController
@RequestMapping("/consultation")
@RequiredArgsConstructor
public class ConsultationController {

    private final ConsultationService consultationService;

    @GetMapping("/page")
    public Result<Page<ConsultationVO>> page(PageQuery query) {
        boolean isDoctor = RoleConst.DOCTOR.equals(UserContext.role());
        if (RoleConst.STUDENT.equals(UserContext.role())) {
            query.setStudentId(UserContext.userId());
        }
        if (isDoctor) {
            // 医生只能看到自己接诊的与等待接诊的（管理员按医生筛选时保留筛选条件）
            query.setDoctorId(null);
        }
        return Result.ok(consultationService.pageQuery(query, isDoctor ? UserContext.userId() : null));
    }

    /** 学生发起问诊 */
    @PostMapping
    @RequireRole(RoleConst.STUDENT)
    public Result<Void> create(@Valid @RequestBody ConsultationDTO dto) {
        consultationService.create(dto, UserContext.userId(), UserContext.get().getName());
        return Result.ok("问诊已提交，请等待医生接诊", null);
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        ConsultationVO vo = consultationService.detail(id);
        checkReadable(vo);
        List<ConsultationMessage> messages = consultationService.messages(id);
        Map<String, Object> data = new HashMap<>();
        data.put("consultation", vo);
        data.put("messages", messages);
        return Result.ok(data);
    }

    @GetMapping("/{id}/messages")
    public Result<List<ConsultationMessage>> messages(@PathVariable Long id) {
        checkReadable(consultationService.detail(id));
        return Result.ok(consultationService.messages(id));
    }

    /** 学生只能查看自己的问诊；医生只能查看自己接诊或待接诊的问诊 */
    private void checkReadable(ConsultationVO vo) {
        String role = UserContext.role();
        if (RoleConst.STUDENT.equals(role) && !UserContext.userId().equals(vo.getStudentId())) {
            throw new BusinessException(403, "无权查看他人的问诊记录");
        }
        if (RoleConst.DOCTOR.equals(role)) {
            boolean mine = UserContext.userId().equals(vo.getDoctorId());
            boolean pending = vo.getDoctorId() == null || Integer.valueOf(0).equals(vo.getStatus());
            if (!mine && !pending) {
                throw new BusinessException(403, "该问诊已由其他医生接诊");
            }
        }
    }

    /** 医生接诊 */
    @PutMapping("/{id}/accept")
    @RequireRole(RoleConst.DOCTOR)
    public Result<Void> accept(@PathVariable Long id) {
        consultationService.accept(id, UserContext.userId());
        return Result.ok("已接诊", null);
    }

    /** 医生回复 / 病历问诊 */
    @PostMapping("/reply")
    @RequireRole(RoleConst.DOCTOR)
    public Result<Void> reply(@RequestBody ConsultationDTO dto) {
        if (dto.getId() == null || !StringUtils.hasText(dto.getReplyContent())) {
            throw new BusinessException(400, "请填写回复内容");
        }
        consultationService.reply(dto, UserContext.get());
        return Result.ok("回复成功", null);
    }

    /** 结束问诊并保存诊断结论 */
    @PutMapping("/{id}/finish")
    @RequireRole(RoleConst.DOCTOR)
    public Result<Void> finish(@PathVariable Long id, @RequestParam(required = false) String diagnosis) {
        ConsultationVO vo = consultationService.detail(id);
        if (vo.getDoctorId() != null && !UserContext.userId().equals(vo.getDoctorId())) {
            throw new BusinessException(403, "只能结束自己接诊的问诊");
        }
        consultationService.finish(id, diagnosis);
        return Result.ok("问诊已结束", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole({RoleConst.ADMIN, RoleConst.STUDENT})
    public Result<Void> delete(@PathVariable Long id) {
        Consultation consultation = consultationService.getById(id);
        if (consultation == null) {
            throw new BusinessException("问诊记录不存在");
        }
        if (RoleConst.STUDENT.equals(UserContext.role())
                && !UserContext.userId().equals(consultation.getStudentId())) {
            throw new BusinessException(403, "只能删除自己的问诊");
        }
        consultationService.remove(id);
        return Result.ok("删除成功", null);
    }
}
