// 【前端测试】【体检排班】验证跨月日期、时段筛选和余号状态。
import test from 'node:test'
import assert from 'node:assert/strict'
import { scheduleEnded, schedulePeriod, addDays, dateLabel, weekday, remaining, slotState } from '../src/booking-utils.mjs'

test('预约日期跨月、跨年与闰日仍对应正确日期和星期', () => {
  assert.equal(addDays('2026-12-31',1),'2027-01-01')
  assert.equal(addDays('2024-02-28',1),'2024-02-29')
  assert.equal(addDays('2026-03-01',-1),'2026-02-28')
  assert.equal(weekday('2026-12-02'),'周三')
  assert.equal(weekday('2027-01-01'),'周五')
  assert.equal(dateLabel('2026-12-04'),'12月4日')
  assert.throws(()=>addDays('2026-02-30',1))
})
test('可选时段区分本人有效预约、取消后的可约状态与满额', () => {
  const slot={id:'SLOT',date:'2026-12-04',start:'08:30',end:'11:30',status:'开放',capacity:20,reserved:19}
  assert.equal(slotState(slot,[],'2026-12-02'),'available')
  assert.equal(slotState(slot,[{scheduleId:'SLOT',status:'已确认'}],'2026-12-02'),'booked')
  assert.equal(slotState(slot,[{scheduleId:'SLOT',status:'已完成'}],'2026-12-02'),'completed')
  assert.equal(slotState(slot,[{scheduleId:'SLOT',status:'已完成',isSimulated:true}],'2026-12-02'),'available')
  assert.equal(slotState(slot,[{scheduleId:'SLOT',status:'已取消'}],'2026-12-02'),'available')
  assert.equal(slotState({...slot,reserved:20},[],'2026-12-02'),'full')
  assert.equal(remaining({...slot,reserved:21}),0)
})
test('时段是否已结束按服务端日期与结束时间判断，关闭时段不可选择', () => {
  const slot={id:'SLOT',date:'2026-12-02',start:'08:30',end:'11:30',status:'开放',capacity:20,reserved:0}
  assert.equal(slotState(slot,[],'2026-12-02','10:00:00'),'available')
  assert.equal(slotState(slot,[],'2026-12-02','11:30:00'),'ended')
  assert.equal(slotState(slot,[],'2026-12-03','08:00:00'),'ended')
  assert.equal(slotState({...slot,status:'关闭'},[],'2026-12-01','08:00:00'),'closed')
})

test('查询时段按开始时间划分，结束分钟起不再可约',()=>{
  assert.deepEqual(['11:59','12:00','17:59','18:00'].map(schedulePeriod),['morning','afternoon','afternoon','evening'])
  const s={date:'2026-12-21',end:'16:30'}
  assert.equal(scheduleEnded(s,s.date,'16:29:59'),false)
  assert.equal(scheduleEnded(s,s.date,'16:30:00'),true)
  assert.equal(scheduleEnded(s,'2026-12-22','08:00:00'),true)
})
