import test from 'node:test'
import assert from 'node:assert/strict'
import { moveQuestion, isAnswered, missingRequiredQuestions, returnedSubmissionForVersion, answersForQuestions, surveySeriesVersions, returnedAssessmentSubmission } from '../src/survey-utils.mjs'

test('题目上移和下移会改变顺序并保留题目内容', () => {
  const questions = [
    { id: 'q1', title: '第一题', required: true, options: ['A', 'B'] },
    { id: 'q2', title: '第二题', scoring: { dimension: 'sleep', scores: [50, 50] } },
    { id: 'q3', title: '第三题' }
  ]

  assert.equal(moveQuestion(questions, 0, 1), true)
  assert.deepEqual(questions.map(question => question.id), ['q2', 'q1', 'q3'])
  assert.equal(questions[1].required, true)
  assert.deepEqual(questions[0].scoring, { dimension: 'sleep', scores: [50, 50] })

  assert.equal(moveQuestion(questions, 2, -1), true)
  assert.deepEqual(questions.map(question => question.id), ['q2', 'q3', 'q1'])
})

test('首题上移、末题下移和非法索引不会改变顺序', () => {
  const questions = [{ id: 'q1' }, { id: 'q2' }]

  assert.equal(moveQuestion(questions, 0, -1), false)
  assert.equal(moveQuestion(questions, 1, 1), false)
  assert.equal(moveQuestion(questions, 5, 1), false)
  assert.equal(moveQuestion(questions, 0, 0), false)
  assert.deepEqual(questions.map(question => question.id), ['q1', 'q2'])
})

test('必答题按单选、多选和文本答案判断是否已填写', () => {
  assert.equal(isAnswered('选项A'), true)
  assert.equal(isAnswered('   '), false)
  assert.equal(isAnswered(['选项A']), true)
  assert.equal(isAnswered([]), false)
  assert.equal(isAnswered(null), false)
})

test('必答完整性检查只返回未填写的必答题', () => {
  const questions = [
    { id: 'single', required: true },
    { id: 'optional', required: false },
    { id: 'multiple', required: true },
    { id: 'text', required: true }
  ]
  const missing = missingRequiredQuestions(questions, {
    single: '选项A',
    optional: '',
    multiple: [],
    text: '  '
  })

  assert.deepEqual(missing.map(question => question.id), ['multiple', 'text'])
  assert.deepEqual(missingRequiredQuestions(questions, {
    single: '选项A', multiple: ['选项A'], text: '补充说明'
  }), [])
  assert.deepEqual(missingRequiredQuestions(null, {}), [])
})

test('只把最新一次真实提交为已退回的记录作为可修改提交', () => {
  const base = { surveyId: 'WJ1', version: 2 }
  const returned = { ...base, id: 'TJ1', status: '已退回', createdAt: '2026-12-17 10:00' }
  const pending = { ...base, id: 'TJ2', status: '待审核', createdAt: '2026-12-17 11:00' }

  assert.equal(returnedSubmissionForVersion([returned, pending], 'WJ1', 2), null)
  assert.equal(returnedSubmissionForVersion([returned], 'WJ1', 2)?.id, 'TJ1')

  const laterReturned = { ...returned, id: 'TJ3', createdAt: '2026-12-17 12:00' }
  assert.equal(returnedSubmissionForVersion([returned, laterReturned], 'WJ1', 2)?.id, 'TJ3')
  assert.equal(returnedSubmissionForVersion([{ ...returned, isSimulated: true }], 'WJ1', 2), null)
  assert.equal(returnedSubmissionForVersion([{ ...returned, version: 3 }], 'WJ1', 2), null)
})

test('同一分钟内按服务端返回顺序判断最新提交', () => {
  const base = { surveyId: 'WJ', version: 2, createdAt: '2026-12-22 09:40' }
  const returned = { ...base, id: 'TJ1', status: '已退回' }
  const pending = { ...base, id: 'TJ2', status: '待审核' }

  assert.equal(returnedSubmissionForVersion([pending, returned], 'WJ', 2), null)
  assert.equal(returnedSubmissionForVersion([returned], 'WJ', 2)?.id, 'TJ1')
})

test('退回问卷重新填写时带入上次答案并复制多选数组', () => {
  const questions = [
    { id: 'q1', type: '多选' },
    { id: 'q2', type: '单选' },
    { id: 'q3', type: '文本' }
  ]
  const previous = { id: 'TJ1', status: '已退回', answers: { q1: ['A', 'B'], q2: 'B' } }
  const answers = answersForQuestions(questions, previous)

  assert.deepEqual(answers, { q1: ['A', 'B'], q2: 'B', q3: '' })
  answers.q1.push('C')
  assert.deepEqual(previous.answers.q1, ['A', 'B'])
  assert.deepEqual(answersForQuestions(questions, null), { q1: [], q2: '', q3: '' })
})

test('版本历史只包含同一问卷系列并按版本倒序', () => {
  const surveys = [
    { id: 'A2', seriesCode: 'A', version: 2, title: 'A V2' },
    { id: 'B1', seriesCode: 'B', version: 1, title: 'B V1' },
    { id: 'A1', seriesCode: 'A', version: 1, title: 'A V1' },
    { id: 'A3', seriesCode: 'A', version: 3, title: 'A V3' }
  ]

  assert.deepEqual(surveySeriesVersions(surveys, surveys[0]).map(item => item.id), ['A3', 'A2', 'A1'])
  assert.deepEqual(surveySeriesVersions(surveys, { id: '单版本', version: 1 }), [])
  const single = [{ id: 'Z1', version: 1 }]
  assert.deepEqual(surveySeriesVersions(single, single[0]).map(item => item.id), ['Z1'])
  assert.deepEqual(surveySeriesVersions(null, single[0]), [])
})

test('评估页只提示最新提交仍为已退回的评估问卷', () => {
  const surveySnapshot = { assessmentEnabled: true }
  const base = { surveyId: 'WJ', version: 2, surveySnapshot }
  const returned = { ...base, id: 'TJ1', status: '已退回', createdAt: '2026-12-22 09:00' }
  const pending = { ...base, id: 'TJ2', status: '待审核', createdAt: '2026-12-22 09:30' }
  const approved = { ...base, id: 'TJ3', status: '已通过', createdAt: '2026-12-22 10:00' }

  assert.equal(returnedAssessmentSubmission([returned])?.id, 'TJ1')
  assert.equal(returnedAssessmentSubmission([pending, returned]), null)
  assert.equal(returnedAssessmentSubmission([approved, returned]), null)
  assert.equal(returnedAssessmentSubmission([{ ...returned, isSimulated: true }]), null)
  assert.equal(returnedAssessmentSubmission([{ ...returned, surveySnapshot: { assessmentEnabled: false } }]), null)
})
