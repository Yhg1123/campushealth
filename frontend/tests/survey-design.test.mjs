// 【前端测试】【健康问卷】验证题目编排、选项及计分配置的有效性。
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { appendOptions, checkSurvey, dimensions, makeQuestion, missingDimensions, moveQuestion, surveyPayload } from '../src/survey-design.mjs'

const doctors = [{id:'doctor'}]
function survey() {
  return {
    title:' 四维自评 ', start:'2026-12-01', end:'2026-12-31', reviewerId:'doctor',
    assessmentEnabled:true, assessmentMethod:'campus-lifestyle-v1',
    questions:Object.keys(dimensions).map(dimension=>({
      ...makeQuestion(dimension,'单选'), title:dimensions[dimension], options:['较少','经常'],
      scoring:{dimension,scores:[0,100]}
    }))
  }
}

test('复制题目独立保存选项和分值，移动题目保留编号和计分配置',()=>{
  const {questions}=survey()
  const copy=makeQuestion('copy','单选',questions[0])
  copy.scoring.scores[0]=30
  copy.options[0]='偶尔'
  questions.push(copy)
  moveQuestion(questions,4,0)
  moveQuestion(questions,0,-1)
  assert.equal(questions[0].id,'copy')
  assert.equal(questions[1].options[0],'较少')
  assert.deepEqual(questions[1].scoring.scores,[0,100])
})

test('按行添加时保留原有分值，拒绝重复和超限选项且不丢失数据',()=>{
  const q=survey().questions[0]
  q.options[0]=''
  assert.equal(appendOptions(q,' 很少\r\n\n偶尔 '),'')
  assert.deepEqual(q.options,['经常','很少','偶尔'])
  assert.deepEqual(q.scoring.scores,[100,50,50])
  const saved=structuredClone(q)
  assert.match(appendOptions(q,' 经常 '),/重复/)
  assert.match(appendOptions(q,Array.from({length:10},(_,i)=>i).join('\n')),/12/)
  assert.deepEqual(q,saved)
})

test('校验定位到具体选项和分值，评分问卷缺维度可预览但不能保存',()=>{
  const draft=survey()
  assert.equal(checkSurvey(draft,doctors),null)
  const question=draft.questions[2]
  question.options[1]=' 较少 '
  assert.equal(checkSurvey(draft,doctors).field,'option1')
  question.options[1]='经常'
  question.scoring.scores[0]=101
  assert.equal(checkSurvey(draft,doctors).field,'score0')
  delete question.scoring
  assert.deepEqual(missingDimensions(draft),['nutrition'])
  assert.equal(checkSurvey(draft,doctors).field,'method')
  assert.equal(checkSurvey(draft,doctors,true),null)
})

test('关闭评估后提交内容移除计分配置，编辑副本仍能切回原分值',()=>{
  const draft=survey()
  draft.assessmentEnabled=false
  const feedback=surveyPayload(draft)
  assert.equal(feedback.title,'四维自评')
  assert.ok(feedback.questions.every(q=>!q.scoring))
  draft.assessmentEnabled=true
  assert.deepEqual(surveyPayload(draft).questions[0].scoring.scores,[0,100])
  assert.equal(checkSurvey(draft,[]).field,'reviewer')
  draft.end='2026-11-30'
  assert.equal(checkSurvey(draft,doctors).field,'end')
})
