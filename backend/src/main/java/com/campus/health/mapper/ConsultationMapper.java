package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.Consultation;
import org.apache.ibatis.annotations.Mapper;

/**
 * Consultation 数据访问层
 */
@Mapper
public interface ConsultationMapper extends BaseMapper<Consultation> {
}
