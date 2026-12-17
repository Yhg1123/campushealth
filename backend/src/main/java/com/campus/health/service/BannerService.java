package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.CacheNames;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Banner;
import com.campus.health.mapper.BannerMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.util.List;

/**
 * 轮播图管理
 *
 * <p>首页轮播图属于"读多写极少"的数据：读取走 Redis 缓存（5 分钟），
 * 新增 / 修改 / 删除时清空该缓存，保证管理端改完立刻生效。</p>
 */
@Service
public class BannerService extends ServiceImpl<BannerMapper, Banner> {

    /** 首页展示的轮播图 */
    @Cacheable(cacheNames = CacheNames.BANNER, key = "'enabled'", sync = true)
    public List<Banner> listEnabled() {
        return list(Wrappers.<Banner>lambdaQuery()
                .eq(Banner::getStatus, 1)
                .orderByAsc(Banner::getSort));
    }

    public Page<Banner> pageQuery(PageQuery query) {
        LambdaQueryWrapper<Banner> wrapper = Wrappers.<Banner>lambdaQuery()
                .like(query.getKeyword() != null && !query.getKeyword().isBlank(), Banner::getTitle, query.getKeyword())
                .eq(query.getStatus() != null, Banner::getStatus, query.getStatus())
                .orderByAsc(Banner::getSort)
                .orderByDesc(Banner::getId);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.BANNER, allEntries = true)
    public boolean save(Banner entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.BANNER, allEntries = true)
    public boolean updateById(Banner entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.BANNER, allEntries = true)
    public boolean removeById(Serializable id) {
        return super.removeById(id);
    }
}
