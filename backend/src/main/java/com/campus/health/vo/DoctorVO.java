package com.campus.health.vo;

import com.campus.health.entity.Doctor;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 医生展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DoctorVO extends Doctor {

    private String hospitalName;
}
