package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.AuditDTO;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.CheckupAppointment;
import com.campus.health.service.AppointmentService;
import com.campus.health.vo.AppointmentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 体检预约
 */
@RestController
@RequestMapping("/appointment")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    /** 预约列表：学生只能看自己的，管理员 / 医生可看全部 */
    @GetMapping("/page")
    public Result<Page<AppointmentVO>> page(PageQuery query) {
        if (RoleConst.STUDENT.equals(UserContext.role())) {
            query.setStudentId(UserContext.userId());
        }
        return Result.ok(appointmentService.pageQuery(query));
    }

    /** 学生发起预约 */
    @PostMapping
    @RequireRole(RoleConst.STUDENT)
    public Result<Void> create(@RequestBody CheckupAppointment appointment) {
        appointment.setStudentId(UserContext.userId());
        appointmentService.create(appointment);
        return Result.ok("预约提交成功，请等待审核", null);
    }

    /** 学生取消预约 */
    @PutMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        CheckupAppointment appointment = appointmentService.getById(id);
        if (appointment == null) {
            throw new BusinessException("预约记录不存在");
        }
        if (RoleConst.STUDENT.equals(UserContext.role())
                && !UserContext.userId().equals(appointment.getStudentId())) {
            throw new BusinessException(403, "只能操作自己的预约");
        }
        appointmentService.cancel(id);
        return Result.ok("已取消预约", null);
    }

    /** 审核预约（管理员 / 医生） */
    @PutMapping("/audit")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Void> audit(@RequestBody AuditDTO dto) {
        appointmentService.audit(dto);
        return Result.ok("审核完成", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!appointmentService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }
}
