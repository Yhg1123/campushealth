package com.campus.health.common;

/**
 * Redis 缓存名称（与 @Cacheable 中的 cacheNames 保持一致）
 */
public final class CacheNames {

    /** 管理端数据看板统计（聚合查询较重，缓存 60 秒） */
    public static final String DASHBOARD = "dashboard";
    /** 首页轮播图（读多写少，写操作后主动清除） */
    public static final String BANNER = "banner";
    /** 体检类型字典 */
    public static final String CHECKUP_TYPE = "checkupType";
    /** 医院字典 */
    public static final String HOSPITAL = "hospital";

    private CacheNames() {
    }
}
