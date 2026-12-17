package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.PageQuery;
import com.campus.health.service.HealthRatingService;
import com.campus.health.vo.HealthRatingVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康评级
 */
@RestController
@RequestMapping("/health-rating")
@RequiredArgsConstructor
public class HealthRatingController {

    private final HealthRatingService healthRatingService;

    @GetMapping("/page")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Page<HealthRatingVO>> page(PageQuery query) {
        return Result.ok(healthRatingService.pageQuery(query));
    }

    /** 学生查看自己的评级历史 */
    @GetMapping("/mine")
    @RequireRole(RoleConst.STUDENT)
    public Result<Page<HealthRatingVO>> mine(PageQuery query) {
        query.setStudentId(UserContext.userId());
        return Result.ok(healthRatingService.pageQuery(query));
    }

    /** 学生最新一条评级 */
    @GetMapping("/latest")
    @RequireRole(RoleConst.STUDENT)
    public Result<HealthRatingVO> latest() {
        return Result.ok(healthRatingService.latestOfStudent(UserContext.userId()));
    }
}
