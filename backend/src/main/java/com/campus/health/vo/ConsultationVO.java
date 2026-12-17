package com.campus.health.vo;

import com.campus.health.entity.Consultation;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 健康问诊展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ConsultationVO extends Consultation {

    private String studentName;
    private String studentNo;
    private String college;
    private String gender;
    private String doctorName;
    private String doctorTitle;
    private String statusText;
    /** 消息条数 */
    private Integer messageCount;
}
