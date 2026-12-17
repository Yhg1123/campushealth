package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.HealthRating;
import org.apache.ibatis.annotations.Mapper;

/**
 * HealthRating 数据访问层
 */
@Mapper
public interface HealthRatingMapper extends BaseMapper<HealthRating> {
}
