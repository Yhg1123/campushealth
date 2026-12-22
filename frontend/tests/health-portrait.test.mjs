// 【前端测试】【健康画像】验证分数、自述与历史资料对动作和人物比例的影响。
import test from 'node:test'
import assert from 'node:assert/strict'
import {portraitState, portraitBuild} from '../src/health-portrait.mjs'

const today = '2026-12-22'
const current = {today, current:true}
const assessment = (scores = [25,25,75,88]) => ({
  studentId:'one', date:'2026-12-19', reviewedAt:'2026-12-19 14:00:00', isSimulated:false,
  score:Math.round(scores.reduce((a,b) => a+b,0)/4),
  dimensions:['sleep','activity','nutrition','recovery'].map((id,i) => ({
    id, label:['睡眠与作息','活动与久坐','饮食与规律','压力与恢复'][i], score:scores[i]
  }))
})

test('53 分、睡眠和活动并列 25 分时默认揉眼，并列维度均标出', () => {
  const a = assessment()
  assert.equal(a.score,53)
  a.dimensions.reverse()
  const result = portraitState(a,current)
  assert.equal(result.pose,'sleep')
  assert.equal(result.label,'需要休息')
  assert.deepEqual(result.highlights,['sleep','activity'])
  assert.match(result.source,/本次评估.*睡眠与作息 25 分/)
})

test('四维关注点分别驱动动作，边界分数与规则快照同步，缺分不推断', () => {
  for (const [i,pose] of ['sleep','stretch','meals','stress'].entries()) {
    const values = [90,90,90,90]
    values[i] = 60
    const a = assessment(values)
    assert.equal(portraitState(a).pose,pose)
    assert.equal(portraitState(a).tone,'adjust')
    a.ruleSnapshot = {thresholds:{stable:80, adjust:65}}
    assert.equal(portraitState(a).tone,'attention')
  }
  assert.equal(portraitState(assessment([80,80,90,90])).pose,'rest')
  assert.equal(portraitState(assessment([0,90,90,90])).pose,'sleep')
  assert.equal(portraitState(assessment([null,90,90,90])).label,'资料待补充')
  assert.equal(portraitState({...assessment(), score:null}).tone,'neutral')
})

test('仅当前本人评估使用自述，否定或单纯提及部位时回到问卷', () => {
  const a = assessment()
  for (const [concern,pose] of [['最近头痛','head'],['今天腹部不适','abdomen'],['膝盖有点疼','knee'],
    ['感觉很累','tired'],['最近压力很大','stress'],['没有头痛，但腿疼','knee'],
    ['没什么压力','sleep'],['头痛已缓解','sleep'],['膝盖不疼了','sleep'],['没有头痛或腹痛','sleep']]) {
    assert.equal(portraitState(a,{...current,concern}).pose,pose,concern)
  }
  const context = {...current,concern:'头痛',followups:[{createdAt:today,trend:'加重',note:'腹痛'}]}
  assert.equal(portraitState(a,context).pose,'abdomen')
  assert.equal(portraitState(a,{...context,current:false}).pose,'sleep')
  assert.equal(portraitState({...a,isSimulated:true},context).pose,'sleep')
})

test('区分否认不适、已经缓解和仍未缓解的描述', () => {
  const a = assessment([90,90,90,90])
  const pose = concern => portraitState(a,{...current,concern}).pose
  for (const concern of ['最近无头痛','今天没头痛','头痛已经缓解','现在不紧张','膝盖疼已经好了','未出现腹痛']) {
    assert.equal(pose(concern),'rest',concern)
  }
  assert.equal(pose('头痛没有缓解'),'head')
  assert.equal(pose('没睡好'),'tired')
  assert.equal(pose('头痛已经缓解，不过膝盖有点疼'),'knee')
})

test('跟进只取七个自然日内最近记录，过期、未来记录均不影响当前状态', () => {
  const pose = followups => portraitState(assessment(),{...current,followups}).pose
  const recent = {createdAt:'2026-12-16 11:59',trend:'加重'}
  assert.equal(pose([recent]),'tired')
  assert.equal(pose([{createdAt:today,trend:'好转',note:'头痛减轻'},recent]),'recover')
  assert.equal(pose([{...recent,createdAt:'2026-12-15 23:59'}]),'sleep')
  assert.equal(pose([{...recent,createdAt:'2026-12-23 00:00'}]),'sleep')
})

test('体型取同一份本人归档报告中的身高体重，历史画像按当时可见的报告回放', () => {
  const a = assessment()
  const appointments = ['old','new','other','class','missing','late','YY20261118001'].map(id => ({
    id,studentId:id==='other'?'two':'one',isSimulated:id==='class',status:'已完成'
  }))
  const record = (sourceId,date,hour=10) => ({
    type:'体检结果',sourceId,studentId:'one',date,values:{height:170,weight:60},
    reportedAt:Date.parse(date+'T'+hour+':00:00+08:00')/1000
  })
  const records = [
    record('other',today),record('class',today),record('YY20261118001',today),
    {...record('missing',today),values:{height:190}},
    {...record('late',a.date,17),values:{height:180,weight:70}},
    record('old',a.date),{...record('new','2026-12-20'),values:{height:197,weight:120}}
  ]
  const build = (current,rows=records) => portraitBuild(a,current,rows,appointments,today)
  assert.deepEqual(build(false),{date:a.date,height:1,width:1})
  assert.deepEqual(build(true),{date:'2026-12-20',height:1.035,width:1.08})
  assert.equal(build(true,records.slice(0,4)),null)
  assert.equal(build(true,[{...records[4],isSimulated:true}]),null)
  assert.equal(build(true,[{...records[4],reportedAt:null}]),null)
  assert.equal(build(true,[{...records[4],studentId:'two'}]),null)
  assert.equal(portraitBuild({...a,isSimulated:true},false,records,appointments,today),null)
})
