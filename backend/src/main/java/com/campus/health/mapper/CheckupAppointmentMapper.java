package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.CheckupAppointment;
import org.apache.ibatis.annotations.Mapper;

/**
 * CheckupAppointment 数据访问层
 */
@Mapper
public interface CheckupAppointmentMapper extends BaseMapper<CheckupAppointment> {
}
