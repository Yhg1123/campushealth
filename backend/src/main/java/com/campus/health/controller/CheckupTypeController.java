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
import com.campus.health.entity.CheckupType;
import com.campus.health.common.BusinessException;
import com.campus.health.service.CheckupTypeService;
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
 * 体检类型管理
 */
@RestController
@RequestMapping("/checkup-type")
@RequiredArgsConstructor
public class CheckupTypeController {

    private final CheckupTypeService checkupTypeService;

    @GetMapping("/page")
    @RequireRole(RoleConst.ADMIN)
    public Result<Page<CheckupType>> page(PageQuery query) {
        return Result.ok(checkupTypeService.pageQuery(query));
    }

    /** 可选套餐列表 */
    @GetMapping("/list")
    public Result<List<CheckupType>> list() {
        return Result.ok(checkupTypeService.listEnabled());
    }

    @PostMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> save(@RequestBody CheckupType checkupType) {
        checkupTypeService.save(checkupType);
        return Result.ok("新增成功", null);
    }

    @PutMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> update(@RequestBody CheckupType checkupType) {
        checkupTypeService.updateById(checkupType);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!checkupTypeService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }
}
