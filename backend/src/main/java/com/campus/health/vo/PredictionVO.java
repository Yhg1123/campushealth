package com.campus.health.vo;

import com.campus.health.entity.DiseasePrediction;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 病情预测展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PredictionVO extends DiseasePrediction {

    private String studentName;
    private String studentNo;
    private String college;
    private String doctorName;
}
