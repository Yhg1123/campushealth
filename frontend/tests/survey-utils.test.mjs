import test from 'node:test'
import assert from 'node:assert/strict'
import { moveQuestion, isAnswered, missingRequiredQuestions } from '../src/survey-utils.mjs'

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
