package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.Hospital;
import org.apache.ibatis.annotations.Mapper;

/**
 * Hospital 数据访问层
 */
@Mapper
public interface HospitalMapper extends BaseMapper<Hospital> {
}
