// 【前端测试】【在线问诊】验证已完成报告的问诊入口及关联规则。
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { isArchivedReport, reportVisit } from '../src/report-consultation.mjs'

const record = { type: '体检结果', studentId: 'student', sourceId: 'exam' }
const appointment = { id: 'exam', studentId: 'student', status: '已完成', resultDoctorId: 'doctor' }

test('仅本人的已完成体检报告开放问诊入口', () => {
  assert.equal(isArchivedReport(record, [appointment]), true)
  assert.equal(isArchivedReport(record, []), false)
  for (const patch of [{ status: '已确认' }, { id: 'other' }, { studentId: 'other' }, { resultDoctorId: null }, { isSimulated: true }]) {
    assert.equal(isArchivedReport(record, [{ ...appointment, ...patch }]), false)
  }
  assert.equal(isArchivedReport({ ...record, type: '问卷评估' }, [appointment]), false)
})

test('同一报告优先继续未结束问诊，已撤销时可重新发起', () => {
  const visit = { examAppointmentId: 'exam', studentId: 'student', status: '已结束' }
  const ignored = [{ ...visit, status: '已撤销' }, { ...visit, studentId: 'other' }, { ...visit, examAppointmentId: null }]
  assert.equal(reportVisit(record, ignored), undefined)
  assert.equal(reportVisit(record, [...ignored, visit]), visit)
  for (const status of ['待接诊', '进行中']) {
    const active = { ...visit, status }
    assert.equal(reportVisit(record, [...ignored, visit, active]), active)
  }
})
