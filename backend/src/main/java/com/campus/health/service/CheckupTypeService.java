package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.CacheNames;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.CheckupType;
import com.campus.health.mapper.CheckupTypeMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.util.List;

/**
 * 体检类型（套餐）管理
 *
 * <p>套餐列表在预约页、问答页都会被读取，属于典型字典数据：Redis 缓存 10 分钟，写操作清空缓存。</p>
 */
@Service
public class CheckupTypeService extends ServiceImpl<CheckupTypeMapper, CheckupType> {

    public Page<CheckupType> pageQuery(PageQuery query) {
        LambdaQueryWrapper<CheckupType> wrapper = Wrappers.<CheckupType>lambdaQuery()
                .like(StringUtils.hasText(query.getKeyword()), CheckupType::getName, query.getKeyword())
                .eq(query.getStatus() != null, CheckupType::getStatus, query.getStatus())
                .orderByDesc(CheckupType::getId);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
    }

    @Cacheable(cacheNames = CacheNames.CHECKUP_TYPE, key = "'enabled'", sync = true)
    public List<CheckupType> listEnabled() {
        return list(Wrappers.<CheckupType>lambdaQuery()
                .eq(CheckupType::getStatus, 1)
                .orderByAsc(CheckupType::getPrice));
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.CHECKUP_TYPE, allEntries = true)
    public boolean save(CheckupType entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.CHECKUP_TYPE, allEntries = true)
    public boolean updateById(CheckupType entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.CHECKUP_TYPE, allEntries = true)
    public boolean removeById(Serializable id) {
        return super.removeById(id);
    }
}
