// 【前端测试】【智能候诊】验证历史回复分段、换行和不同编号格式的显示。
import test from 'node:test'
import assert from 'node:assert/strict'
import { layoutAiReply } from '../src/ai-reply-layout.mjs'

test('旧候诊消息的提示、开场、追问、后续安排与紧急提醒分别显示', () => {
  const text = 'AI候诊参考，尚未经医生审核。\n你好，感谢你主动跟进健康状况。目前我想了解三点：1）最近有不适吗，持续多久；2）既往有无慢性病；3）有无过敏。若方便，可记录变化。后续可向校医院咨询。如有紧急不适，请立即寻求急救。'
  const parts = layoutAiReply(text)
  assert.deepEqual(parts.map(p => p.marker + p.text), [
    'AI候诊参考，尚未经医生审核。',
    '你好，感谢你主动跟进健康状况。目前我想了解三点：',
    '1）最近有不适吗，持续多久；', '2）既往有无慢性病；', '3）有无过敏。',
    '若方便，可记录变化。', '后续可向校医院咨询。', '如有紧急不适，请立即寻求急救。'
  ])
})

test('回复中的换行和不同编号格式可以混用，空行不会产生空段落', () => {
  assert.deepEqual(layoutAiReply('请补充：\r\n\r\n（1） 起始时间？ 2) 有无变化？\n3、其他情况？\n\n谢谢。')
    .map(p => [p.marker, p.text]), [['','请补充：'],['（1）','起始时间？'],['2)','有无变化？'],['3、','其他情况？'],['','谢谢。']])
  assert.deepEqual(layoutAiReply('①问题一；②问题二。\n1. 回答一\n2. 回答二').map(p => p.marker), ['①','②','1.','2.'])
  assert.deepEqual(layoutAiReply(' \n '), [])
})

test('保留数值、日期、时间及标点，普通长回复按一到两句话分段', () => {
  const first = '早上 8:30 记录的体温：37.5℃。1.5 小时后再记录了变化。'
  const last = '12 月 20 日的记录也在。'
  assert.deepEqual(layoutAiReply(first + last).map(p => p.text), [first, last])
})

test('流式回复分段时保留每个前缀中的全部文字和编号', () => {
  const text = '你好。\n请补充：1）开始时间？2）持续多久？\n\n下一步可以记录近期变化。'
  for (let i = 1; i <= text.length; i++) {
    const prefix = text.slice(0, i)
    assert.equal(layoutAiReply(prefix).map(p => p.marker + p.text).join(''), prefix.replaceAll('\n',''))
  }
})
