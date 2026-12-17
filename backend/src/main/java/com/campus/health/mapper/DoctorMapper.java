package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.Doctor;
import org.apache.ibatis.annotations.Mapper;

/**
 * Doctor 数据访问层
 */
@Mapper
public interface DoctorMapper extends BaseMapper<Doctor> {
}
