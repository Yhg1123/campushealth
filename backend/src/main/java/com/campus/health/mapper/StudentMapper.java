package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.Student;
import org.apache.ibatis.annotations.Mapper;

/**
 * Student 数据访问层
 */
@Mapper
public interface StudentMapper extends BaseMapper<Student> {
}
