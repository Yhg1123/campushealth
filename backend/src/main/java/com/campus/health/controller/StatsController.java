package com.campus.health.controller;

import com.campus.health.common.CacheNames;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.LoginLogEntry;
import com.campus.health.service.LoginLogService;
import com.campus.health.service.StatsService;
import com.campus.health.vo.DashboardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 数据看板
 *
 * <p>看板数据默认走 Redis 缓存（60 秒）；点击"刷新数据"时前端带 {@code refresh=true}，
 * 服务端先清除缓存再重新并行聚合，保证能看到最新数据。</p>
 */
@RestController
@RequestMapping("/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;
    private final LoginLogService loginLogService;
    private final CacheManager cacheManager;

    @GetMapping("/dashboard")
    @RequireRole(RoleConst.ADMIN)
    public Result<DashboardVO> dashboard(@RequestParam(value = "refresh", required = false, defaultValue = "false")
                                         boolean refresh) {
        if (refresh) {
            Cache cache = cacheManager.getCache(CacheNames.DASHBOARD);
            if (cache != null) {
                cache.clear();
            }
        }
        return Result.ok(statsService.dashboard());
    }

    @GetMapping("/student")
    @RequireRole(RoleConst.STUDENT)
    public Result<Map<String, Object>> studentDashboard() {
        return Result.ok(statsService.studentDashboard(UserContext.userId()));
    }

    /** 最近登录记录（Redis 中最多保留 200 条） */
    @GetMapping("/login-logs")
    @RequireRole(RoleConst.ADMIN)
    public Result<List<LoginLogEntry>> loginLogs(@RequestParam(value = "limit", required = false, defaultValue = "20")
                                                 int limit) {
        return Result.ok(loginLogService.recent(limit));
    }
}
