// 【前端】【在线问诊】从体检报告整理问诊上下文，让医生可以追溯原报告。
// 【前端】功能模块 · 体检报告与后续问诊。报告来源是体检预约，问诊病历另行归档。
export function isArchivedReport(record, appointments) {
  return record.type === '体检结果' && appointments.some(a =>
    a.id === record.sourceId && a.studentId === record.studentId &&
    a.status === '已完成' && a.resultDoctorId && !a.isSimulated)
}

export function reportVisit(record, consultations) {
  const visits = consultations.filter(c => c.studentId === record.studentId && c.examAppointmentId === record.sourceId)
  return visits.find(c => c.status === '待接诊' || c.status === '进行中') ||
    visits.find(c => c.status === '已结束')
}
