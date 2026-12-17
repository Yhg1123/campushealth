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
import com.campus.health.entity.Banner;
import com.campus.health.common.BusinessException;
import com.campus.health.service.BannerService;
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
 * 轮播图管理
 */
@RestController
@RequestMapping("/banner")
@RequiredArgsConstructor
public class BannerController {

    private final BannerService bannerService;

    /** 首页轮播图（所有登录用户） */
    @GetMapping("/list")
    public Result<List<Banner>> list() {
        return Result.ok(bannerService.listEnabled());
    }

    @GetMapping("/page")
    @RequireRole(RoleConst.ADMIN)
    public Result<Page<Banner>> page(PageQuery query) {
        return Result.ok(bannerService.pageQuery(query));
    }

    @PostMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> save(@RequestBody Banner banner) {
        bannerService.save(banner);
        return Result.ok("新增成功", null);
    }

    @PutMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> update(@RequestBody Banner banner) {
        bannerService.updateById(banner);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!bannerService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }
}
