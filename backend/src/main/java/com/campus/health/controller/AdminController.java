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
import com.campus.health.entity.Admin;
import com.campus.health.common.BusinessException;
import com.campus.health.service.AdminService;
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
 * 管理员信息管理
 */
@RestController
@RequestMapping("/admin")
@RequireRole(RoleConst.ADMIN)
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/page")
    public Result<Page<Admin>> page(PageQuery query) {
        return Result.ok(adminService.pageQuery(query));
    }

    @GetMapping("/{id}")
    public Result<Admin> detail(@PathVariable Long id) {
        Admin admin = adminService.getById(id);
        if (admin == null) {
            throw new BusinessException(404, "管理员信息不存在");
        }
        return Result.ok(admin);
    }

    @PostMapping
    public Result<Void> save(@RequestBody Admin admin) {
        adminService.saveAdmin(admin);
        return Result.ok("新增成功", null);
    }

    @PutMapping
    public Result<Void> update(@RequestBody Admin admin) {
        adminService.saveAdmin(admin);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        if (!adminService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }

    @PutMapping("/{id}/reset-password")
    public Result<Void> resetPassword(@PathVariable Long id) {
        adminService.resetPassword(id);
        return Result.ok("密码已重置为 123456", null);
    }
}
