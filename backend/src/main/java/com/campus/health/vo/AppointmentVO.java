package com.campus.health.vo;

import com.campus.health.entity.CheckupAppointment;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 体检预约展示对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AppointmentVO extends CheckupAppointment {

    private String studentName;
    private String studentNo;
    private String college;
    private String checkupTypeName;
    private String hospitalName;
    private String doctorName;
    private String statusText;
}
