package com.campus.health.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.health.entity.SurveyQuestion;
import org.apache.ibatis.annotations.Mapper;

/**
 * SurveyQuestion 数据访问层
 */
@Mapper
public interface SurveyQuestionMapper extends BaseMapper<SurveyQuestion> {
}
