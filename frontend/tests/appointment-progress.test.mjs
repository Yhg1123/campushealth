import test from 'node:test'
import assert from 'node:assert/strict'
import {appointmentProgress} from '../src/appointment-utils.mjs'
import {schedulePeriod} from '../src/booking-utils.mjs'

test('排班按开始时间区分上午、下午和晚间',()=>{
  assert.deepEqual(['11:59','12:00','17:59','18:00'].map(schedulePeriod),['morning','afternoon','afternoon','evening'])
})
test('待确认只提示等待，取消时不虚构确认步骤',()=>{
  const pending={status:'待确认',createdAt:'09:00'}
  assert.equal(appointmentProgress(pending).at(-1).pending,true)
  assert.deepEqual(appointmentProgress({...pending,status:'已取消',cancelledAt:'09:01'}),
    [{label:'已提交',at:'09:00'},{label:'已取消',at:'09:01'}])
})
test('确认后的取消和完成分别保留真实节点',()=>{
  const confirmed={createdAt:'09:00',confirmedAt:'09:01'}
  const cancelled=appointmentProgress({...confirmed,status:'已取消',cancelledAt:'09:02'})
  assert.deepEqual(cancelled.map(s=>s.label),['已提交','已确认','已取消'])
  const finished=appointmentProgress({...confirmed,status:'已完成',completedAt:'10:00'})
  assert.deepEqual(finished.map(s=>s.at),['09:00','09:01','10:00'])
})
test('历史完成记录没有确认时间时不回填提交时间',()=>{
  const steps=appointmentProgress({status:'已完成',createdAt:'09:00',confirmedAt:'',completedAt:''})
  assert.deepEqual(steps.map(s=>s.at),['09:00','',''])
})
