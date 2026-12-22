// 【前端测试】【在线问诊】核对病历要点、未填项和医生原有草稿。
import test from 'node:test'
import assert from 'node:assert/strict'
import {archiveSummary, describeFacts} from '../src/consultation-facts.mjs'

test('未选项不推断为无，医生的草稿保持原有换行',()=>{
  assert.equal(archiveSummary({}, '摘要\n处理意见'), '摘要\n处理意见')
  assert.equal(describeFacts({history:{choice:'无',detail:'旧内容'},allergy:{choice:'不清楚'}}), '既往病史：无\n过敏史：不清楚')
})
test('自定义时长和病史说明必须填入内容',()=>{
  const duration={choice:'其他',detail:'  '}
  assert.throws(()=>archiveSummary({duration},'手写内容'),/持续时间/)
  duration.detail=' 6 小时 '
  const medication={choice:'有',detail:''}
  assert.throws(()=>archiveSummary({duration,medication},'手写内容'),/近期用药说明/)
  medication.detail='已核对用药时间'
  assert.equal(archiveSummary({duration,medication},'摘要'), '持续时间：6 小时\n近期用药：已核对用药时间\n摘要')
})
test('自动整理的项目计入归档总字数，不能替代医生摘要',()=>{
  const facts={history:{choice:'无'}}
  const remaining=4000-describeFacts(facts).length-1
  assert.equal(archiveSummary(facts,'字'.repeat(remaining)).length,4000)
  assert.throws(()=>archiveSummary(facts,'字'.repeat(remaining+1)),/4000/)
  assert.throws(()=>archiveSummary(facts,' '),/病历摘要/)
})
