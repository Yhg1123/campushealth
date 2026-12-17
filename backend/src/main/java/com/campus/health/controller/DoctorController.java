package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RequireRole;
import com.campus.health.common.BusinessException;
import com.campus.health.common.Result;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RoleConst;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.common.BusinessException;
import com.campus.health.entity.Doctor;
import com.campus.health.common.BusinessException;
import com.campus.health.service.DoctorService;
import com.campus.health.common.BusinessException;
import com.campus.health.vo.DoctorVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 医生信息管理
 */
@RestController
@RequestMapping("/doctor")
@RequiredArgsConstructor
public class DoctorController {

    private final DoctorService doctorService;

    @GetMapping("/page")
    @RequireRole(RoleConst.ADMIN)
    public Result<Page<DoctorVO>> page(PageQuery query) {
        return Result.ok(doctorService.pageQuery(query));
    }

    /** 学生端选择问诊医生 */
    @GetMapping("/list")
    public Result<List<DoctorVO>> list() {
        return Result.ok(doctorService.listAvailable());
    }

    @GetMapping("/{id}")
    public Result<DoctorVO> detail(@PathVariable Long id) {
        return Result.ok(doctorService.detail(id));
    }

    @PostMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> save(@RequestBody Doctor doctor) {
        doctorService.saveDoctor(doctor);
        return Result.ok("新增成功，初始密码 123456", null);
    }

    @PutMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> update(@RequestBody Doctor doctor) {
        doctorService.saveDoctor(doctor);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!doctorService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }

    @PutMapping("/{id}/reset-password")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> resetPassword(@PathVariable Long id) {
        doctorService.resetPassword(id);
        return Result.ok("密码已重置为 123456", null);
    }
}
