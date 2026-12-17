package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.HealthRecord;
import com.campus.health.service.HealthRatingService;
import com.campus.health.service.HealthRecordService;
import com.campus.health.vo.HealthRecordVO;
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
 * 健康档案
 */
@RestController
@RequestMapping("/health-record")
@RequiredArgsConstructor
public class HealthRecordController {

    private final HealthRecordService healthRecordService;
    private final HealthRatingService healthRatingService;

    @GetMapping("/page")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Page<HealthRecordVO>> page(PageQuery query) {
        return Result.ok(healthRecordService.pageQuery(query));
    }

    /** 学生查看自己的档案 */
    @GetMapping("/mine")
    @RequireRole(RoleConst.STUDENT)
    public Result<List<HealthRecordVO>> mine() {
        return Result.ok(healthRecordService.listOfStudent(UserContext.userId()));
    }

    @GetMapping("/{id}")
    public Result<HealthRecordVO> detail(@PathVariable Long id) {
        return Result.ok(healthRecordService.detail(id));
    }

    @PostMapping
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Void> save(@RequestBody HealthRecord record) {
        healthRecordService.saveRecord(record, doctorIdOrNull());
        return Result.ok("档案已保存，健康评级已自动生成", null);
    }

    @PutMapping
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Void> update(@RequestBody HealthRecord record) {
        healthRecordService.saveRecord(record, doctorIdOrNull());
        return Result.ok("档案已更新，健康评级已重新计算", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        healthRecordService.removeRecord(id);
        return Result.ok("删除成功", null);
    }

    /** 重新计算评级 */
    @PostMapping("/{id}/rating")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Void> regenerate(@PathVariable Long id) {
        healthRatingService.generateForRecord(healthRecordService.getById(id), doctorIdOrNull());
        return Result.ok("评级已重新生成", null);
    }

    private Long doctorIdOrNull() {
        return RoleConst.DOCTOR.equals(UserContext.role()) ? UserContext.userId() : null;
    }
}
