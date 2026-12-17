package com.campus.health.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 体检预约
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("checkup_appointment")
public class CheckupAppointment extends BaseEntity {

    private Long studentId;
    private Long checkupTypeId;
    private Long hospitalId;
    /** 预约日期 */
    private LocalDate appointmentDate;
    /** 预约时段，如 08:00-10:00 */
    private String timeSlot;
    /** 0 待审核 1 已通过 2 已驳回 3 已完成 4 已取消 */
    private Integer status;
    /** 学生备注 */
    private String remark;
    /** 审核意见 */
    private String auditRemark;
    /** 审核医生 */
    private Long doctorId;
}
