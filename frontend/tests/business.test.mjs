// 【前端测试】【数据备份】使用测试夹具验证备份往返、数据关联与问卷快照。
import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed, DEMO_DAY } from '../src/seed.js'
import { validateData, normalizeData, createBackup, parseBackup } from './fixtures/persistence.mjs'
import { createSubmission, buildAssessment } from './fixtures/survey.mjs'

test('完整备份往返保留业务数据及问卷快照', () => {
  const seed = createSeed()
  assert.deepEqual(parseBackup(createBackup(seed, DEMO_DAY)).data, seed)
})

test('拒绝损坏JSON、不兼容文件、原型字段及无效关联', () => {
  assert.throws(() => parseBackup('{'), /JSON/)
  assert.throws(() => parseBackup('{}'), /本系统/)
  assert.throws(() => parseBackup(createBackup(createSeed(), DEMO_DAY).replace('"data": {', '"data": {"__proto__":{},')), /无效字段/)
  const seed = createSeed(); seed.appointments[0].scheduleId = 'MISSING'
  assert.throws(() => validateData(seed), /排班不存在/)
})

test('无效名额、重复有效预约及错误快照无法导入', () => {
  const seed = createSeed(); seed.schedules[0].reserved = 501
  assert.throws(() => validateData(seed), /名额无效/)
  const duplicate = createSeed(); duplicate.appointments.push({...duplicate.appointments[0], id:'DUPLICATE'})
  duplicate.schedules.find(s=>s.id==='SC007').reserved=2
  assert.throws(() => validateData(duplicate), /重复的有效预约/)
  const snapshot = createSeed(); snapshot.submissions[0].surveySnapshot.version=999
  assert.throws(() => validateData(snapshot), /快照无效/)
})

test('旧数据只能从同一版本补全快照', () => {
  const seed = createSeed()
  // Exercise the historical allowlisted rule, independently of today's seed label.
  seed.rules[0].name = '生活习惯教学规则'
  for (const item of seed.submissions) {delete item.questionSnapshot;delete item.surveySnapshot}
  delete seed.rules[0].scoringMethod
  const upgraded = normalizeData(seed)
  assert.ok(upgraded.submissions[0].questionSnapshot)
  assert.equal(upgraded.submissions[1].version, 1)
  assert.equal(upgraded.submissions[1].questionSnapshot, undefined)
  assert.equal(upgraded.rules[0].scoringMethod, 'option-index-v1')
})

function submit(survey, answers) {
  return createSubmission(survey, answers, {id:'TEST-SUBMISSION',studentId:'S001',createdAt:DEMO_DAY+' 12:00',day:DEMO_DAY})
}
const answers = () => ({q1:'6至8小时',q2:'每周1至2次',q3:['规律作息'],q4:''})

test('必答、选项归属、重复多选与截止状态校验', () => {
  const survey = createSeed().surveys[0]
  assert.throws(() => submit(survey,{...answers(),q1:'   '}), /必答题/)
  assert.throws(() => submit(survey,{...answers(),q1:'不存在的选项'}), /当前版本/)
  assert.throws(() => submit(survey,{...answers(),q3:['规律作息','规律作息']}), /重新选择/)
  assert.throws(() => submit({...survey,status:'已关闭'},answers()), /已关闭/)
  assert.throws(() => submit({...survey,end:'2026-11-01'},answers()), /填写时间/)
})

test('审核只使用提交快照且按各题选项数量归一化', () => {
  const seed = createSeed(), survey = seed.surveys[0]
  survey.questions[0].options.push('演示第四选项')
  const submission = submit(survey,{...answers(),q1:'演示第四选项',q2:'每周3次及以上'})
  survey.questions[0].options=['后续版本选项']
  const result=buildAssessment(submission,seed.rules[0],{id:'A',day:DEMO_DAY})
  assert.equal(result.score,100)
  assert.equal(result.questionSnapshot[0].options.length,4)
  seed.rules[0].version=3
  assert.equal(result.ruleSnapshot.version,1)
})

test('缺少答案、评分开关或可用算法时保留空分值', () => {
  const seed=createSeed(), submission=submit(seed.surveys[0],answers())
  const evaluate=(s,r)=>buildAssessment(s,r,{id:'A',day:DEMO_DAY})
  assert.equal(evaluate(submission,undefined).score,null)
  assert.equal(evaluate(submission,{...seed.rules[0],enabled:false}).score,null)
  assert.equal(evaluate(submission,{...seed.rules[0],scoringMethod:'unimplemented'}).score,null)
  submission.answers.q1=''
  assert.equal(evaluate(submission,seed.rules[0]).score,null)
  submission.surveySnapshot.assessmentEnabled=false
  assert.equal(evaluate(submission,seed.rules[0]).score,null)
  delete submission.questionSnapshot
  assert.throws(()=>evaluate(submission,seed.rules[0]),/快照/)
})
