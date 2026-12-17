package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.Admin;
import org.apache.ibatis.annotations.Mapper;

/**
 * Admin 数据访问层
 */
@Mapper
public interface AdminMapper extends BaseMapper<Admin> {
}
