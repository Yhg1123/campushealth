// 【前端测试】【体检预约】核对跨科室时间冲突、可约日期与医生待录入范围。
import test from 'node:test'
import assert from 'node:assert/strict'
import { slotState, overlappingAppointment, validBookingDate } from '../src/booking-utils.mjs'
import { examPhase } from '../src/appointment-utils.mjs'
import { doctorChoices } from '../src/mobile/health.mjs'

const date='2026-12-21'
const slot={id:'s1',date,start:'09:00',end:'10:00',capacity:3,reserved:1,status:'开放',doctorId:'d',hospitalId:'h'}
const prior={id:'a1',scheduleId:'s2',status:'待确认',slot:{date,start:'09:30',end:'10:30',hospitalId:'other'}}

test('跨科室同一时段、交叉和完全覆盖均冲突，已约的原时段可查看',()=>{
  for(const [start,end] of [['08:00','09:01'],['09:00','10:00'],['08:00','11:00'],['09:12','09:30'],['09:59','10:10']]){
    for(const status of ['待确认','已确认','已完成']){
      const appointment={...prior,status,slot:{date,start,end}}
      assert.equal(slotState(slot,[appointment],date),'conflict')
      assert.equal(overlappingAppointment(slot,[appointment]),appointment)
    }
  }
  assert.equal(slotState(slot,[{...prior,scheduleId:'s1'}],date),'booked')
  assert.equal(slotState({...slot,reserved:3},[prior],date),'full')
  assert.equal(slotState(slot,[prior],date,'10:00'),'ended')
})

test('相邻日期、首尾相接、已取消、已过期和模拟记录不占用其他时段',()=>{
  for(const change of [{status:'已取消'},{status:'已过期'},{isSimulated:true},
    {slot:{...prior.slot,date:'2026-12-22'}},{slot:{date,start:'08:00',end:'09:00:00'}},
    {slot:{date,start:'10:00:00',end:'11:00:00'}}]){
    assert.equal(slotState(slot,[{...prior,...change}],date),'available')
  }
  assert.equal(slotState(slot,[{...prior,slot:null,guide:prior.slot}],date),'conflict')
})

test('找医生的有余号筛选跳过冲突，优先提供下一场可约排班',()=>{
  const input={doctors:[{id:'d',hospitalId:'h',name:'校医'}],schedules:[slot],appointments:[prior],today:date,onlyBookable:true}
  assert.equal(doctorChoices(input).length,0)
  const next={...slot,id:'s3',start:'10:30',end:'11:00'}
  assert.deepEqual(doctorChoices({...input,schedules:[slot,next]})[0].slots,[next])
})

test('预约直达日期必须存在且能展示完整一周',()=>{
  assert.ok(validBookingDate(date,date))
  assert.ok(validBookingDate('2028-02-29',date))
  for(const value of ['2026-12-20','2027-02-29','2027-01-4','非法日期','9999-12-26',null]){
    assert.equal(validBookingDate(value,date),false)
  }
})

test('医生待录入只收录已核验到场的正式预约',()=>{
  const confirmed={status:'已确认'}
  assert.equal(examPhase(confirmed,slot,date),'arrival')
  assert.equal(examPhase({...confirmed,arrivedAt:date},slot,date),'ready')
  assert.equal(examPhase({...confirmed,arrivedAt:date},slot,'2026-12-22'),'ready')
  assert.equal(examPhase(confirmed,slot,'2026-12-20'),'upcoming')
  assert.equal(examPhase({...confirmed,isSimulated:true},slot,date),'')
  assert.equal(examPhase(confirmed,null,date),'')
  assert.equal(examPhase({status:'已完成'},slot,date),'archived')
  for(const status of ['已取消','待确认'])assert.equal(examPhase({status},slot,date),'')
})
