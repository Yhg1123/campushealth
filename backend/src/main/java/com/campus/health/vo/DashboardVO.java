package com.campus.health.vo;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 首页数据看板
 */
@Data
public class DashboardVO {

    private Long studentCount;
    private Long doctorCount;
    private Long appointmentCount;
    private Long consultationCount;
    private Long recordCount;
    private Long questionnaireCount;

    /** 待处理事项 */
    private Long pendingAppointment;
    private Long pendingConsultation;
    private Long pendingSurveyAnswer;

    /** 健康评级分布 */
    private List<Map<String, Object>> ratingDistribution;

    /** 近 7 天体检预约趋势 */
    private List<Map<String, Object>> appointmentTrend;

    /** 体检预约状态分布 */
    private List<Map<String, Object>> appointmentDistribution;

    /** 问诊状态分布 */
    private List<Map<String, Object>> consultationDistribution;
}
