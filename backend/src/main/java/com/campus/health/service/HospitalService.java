package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.CacheNames;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Hospital;
import com.campus.health.mapper.HospitalMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.util.List;

/**
 * 医院信息管理
 *
 * <p>医院列表用于预约页下拉，缓存 10 分钟；新增 / 修改 / 删除后清空缓存。</p>
 */
@Service
public class HospitalService extends ServiceImpl<HospitalMapper, Hospital> {

    public Page<Hospital> pageQuery(PageQuery query) {
        LambdaQueryWrapper<Hospital> wrapper = Wrappers.<Hospital>lambdaQuery()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Hospital::getName, query.getKeyword())
                        .or().like(Hospital::getAddress, query.getKeyword()))
                .eq(query.getStatus() != null, Hospital::getStatus, query.getStatus())
                .orderByDesc(Hospital::getId);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
    }

    @Cacheable(cacheNames = CacheNames.HOSPITAL, key = "'enabled'", sync = true)
    public List<Hospital> listEnabled() {
        return list(Wrappers.<Hospital>lambdaQuery()
                .eq(Hospital::getStatus, 1)
                .orderByAsc(Hospital::getId));
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.HOSPITAL, allEntries = true)
    public boolean save(Hospital entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.HOSPITAL, allEntries = true)
    public boolean updateById(Hospital entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(cacheNames = CacheNames.HOSPITAL, allEntries = true)
    public boolean removeById(Serializable id) {
        return super.removeById(id);
    }
}
