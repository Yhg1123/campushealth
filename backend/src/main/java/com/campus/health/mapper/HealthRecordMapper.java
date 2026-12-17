package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.HealthRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * HealthRecord 数据访问层
 */
@Mapper
public interface HealthRecordMapper extends BaseMapper<HealthRecord> {
}
