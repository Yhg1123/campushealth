// 【前端测试】【预置资料】验证历史记录文字调整后仍能区分资料来源和版本。
import test from 'node:test'
import assert from 'node:assert/strict'
import {formatWorkspaceCopy} from '../src/preset-copy.mjs'

test('旧版问卷、规则、排班及转诊使用简洁文案，保留来源和版本', () => {
  const hospital = {name:'西安综合医院（演示）'}
  const data = {
    hospitals:[hospital],
    schedules:[{notes:'课程示例排班；请以管理员确认后的体检指引为准。'}],
    appointments:[{guide:{hospitalName:hospital.name}}],
    records:[{title:'测试数据 · 基础健康检查记录',summary:'课程测试数据：演示学生的体检检查记录。'}],
    referrals:[{isSimulated:true,hospitalSnapshot:{...hospital},reason:'课程模拟：演示已归档问诊后的院外进一步咨询流程，不代表实际诊疗建议。'}],
    surveys:[{description:'评分仅供参考。示例记录均为课程模拟，不代表组员真实健康情况。'}],
    rules:[{name:'生活习惯教学规则',version:1,description:'按演示问卷的已保存答案生成生活习惯参考分值。'}],
    assessments:[{isSimulated:true,rule:'生活习惯教学规则 V1',explanation:'课程测试数据：保留计分依据。'}],
    logs:[{action:'安装多轮模拟问诊资料'}],
  }
  formatWorkspaceCopy(data)
  assert.doesNotMatch(JSON.stringify(data),/演示|教学|课程模拟|课程测试数据|示例|模拟问诊/)
  assert.equal(data.records[0].isSimulated,true)
  assert.equal(data.records[0].title,'基础健康检查记录')
  assert.equal(data.assessments[0].rule,'生活习惯参考规则 V1')
  assert.equal(data.assessments[0].explanation,'保留计分依据。')
  assert.equal(data.rules[0].version,1)
  assert.equal(data.referrals[0].hospitalSnapshot.name,'西安综合医院')
  assert.equal(data.appointments[0].guide.hospitalName,hospital.name)
})

test('问诊和问卷只整理预置内容，保留原始状态以便筛选', () => {
  const data = {
    consultations:[{isSimulated:true,subject:'课程模拟 · 体检准备',messages:[
      {content:'课程模拟情景：我想了解体检流程。'},
      {content:'课程模拟 · AI候诊示例（预置内容）\n请查看体检指引。'}
    ],aiBrief:{example:true,text:'课程模拟交接示例（预置内容，非实时AI生成）\n咨询体检安排。'}}],
    submissions:[{isSimulated:true,status:'模拟已归档',answers:{a:'课程模拟回答：作息变化；不代表组员实际情况。'}}],
  }
  formatWorkspaceCopy(data)
  const c=data.consultations[0], s=data.submissions[0]
  assert.equal(c.subject,'体检准备')
  assert.equal(c.aiBrief.text,'咨询体检安排。')
  assert.deepEqual(c.messages.map(m=>m.content),['我想了解体检流程。','请查看体检指引。'])
  assert.equal(s.answers.a,'作息变化')
  assert.equal(s.isSimulated,true)
  assert.equal(s.status,'模拟已归档')
})

test('保留师生自填文字、医生记录、账号和业务编号', () => {
  const text='课程模拟：最近要做课堂演示。'
  const data={
    records:[{operator:'值班医生',title:'健康问诊',summary:text}],
    users:[{name:'校医测试账号',number:'DEMO-D001'}],
    consultations:[{subject:'课程模拟 · 紧张',messages:[{content:text}],summary:text}],
    submissions:[{answers:{a:'课程模拟回答：希望调整作息。'},comment:text}],
    appointments:[{id:'YY-DEMO-002',status:'已完成'}]
  }
  const before=structuredClone(data)
  formatWorkspaceCopy(data)
  assert.deepEqual(data,before)
})
