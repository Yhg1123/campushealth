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
import com.campus.health.entity.Hospital;
import com.campus.health.common.BusinessException;
import com.campus.health.service.HospitalService;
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
 * 医院信息管理
 */
@RestController
@RequestMapping("/hospital")
@RequiredArgsConstructor
public class HospitalController {

    private final HospitalService hospitalService;

    @GetMapping("/page")
    @RequireRole(RoleConst.ADMIN)
    public Result<Page<Hospital>> page(PageQuery query) {
        return Result.ok(hospitalService.pageQuery(query));
    }

    /** 可预约医院列表 */
    @GetMapping("/list")
    public Result<List<Hospital>> list() {
        return Result.ok(hospitalService.listEnabled());
    }

    @PostMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> save(@RequestBody Hospital hospital) {
        hospitalService.save(hospital);
        return Result.ok("新增成功", null);
    }

    @PutMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> update(@RequestBody Hospital hospital) {
        hospitalService.updateById(hospital);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!hospitalService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }
}
