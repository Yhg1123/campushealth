package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.Banner;
import org.apache.ibatis.annotations.Mapper;

/**
 * Banner 数据访问层
 */
@Mapper
public interface BannerMapper extends BaseMapper<Banner> {
}
