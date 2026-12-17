package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RequireRole;
import com.campus.health.common.BusinessException;
import com.campus.health.common.Result;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RoleConst;
import com.campus.health.common.BusinessException;
import com.campus.health.common.UserContext;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.common.BusinessException;
import com.campus.health.entity.Student;
import com.campus.health.common.BusinessException;
import com.campus.health.service.StudentService;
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
 * 高校学生信息管理
 */
@RestController
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;

    @GetMapping("/page")
    @RequireRole(RoleConst.ADMIN)
    public Result<Page<Student>> page(PageQuery query) {
        return Result.ok(studentService.pageQuery(query));
    }

    /** 学生本人资料 */
    @GetMapping("/profile")
    @RequireRole(RoleConst.STUDENT)
    public Result<Student> profile() {
        return Result.ok(studentService.getById(UserContext.userId()));
    }

    /** 学生本人完善资料 */
    @PutMapping("/profile")
    @RequireRole(RoleConst.STUDENT)
    public Result<Void> updateProfile(@RequestBody Student student) {
        student.setId(UserContext.userId());
        studentService.updateProfile(student);
        return Result.ok("资料已更新", null);
    }

    @GetMapping("/{id}")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Student> detail(@PathVariable Long id) {
        Student student = studentService.getById(id);
        if (student == null) {
            throw new BusinessException(404, "学生信息不存在");
        }
        return Result.ok(student);
    }

    @PostMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> save(@RequestBody Student student) {
        studentService.saveStudent(student);
        return Result.ok("新增成功，初始密码 123456", null);
    }

    @PutMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> update(@RequestBody Student student) {
        studentService.saveStudent(student);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!studentService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }

    @PutMapping("/{id}/reset-password")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> resetPassword(@PathVariable Long id) {
        studentService.resetPassword(id);
        return Result.ok("密码已重置为 123456", null);
    }
}
