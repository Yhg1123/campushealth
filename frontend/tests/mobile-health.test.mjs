// 【前端测试】【医生查询】验证手机端医生筛选、在岗信息与预约跳转参数。
import test from 'node:test'
import assert from 'node:assert/strict'
import {openCampusSchedules} from '../src/booking-utils.mjs'
import {doctorChoices, bookingQuery,tabs} from '../src/mobile/health.mjs'
import {scoreChange,comparableHistory} from '../src/assessment-history.mjs'

const today='2026-12-17'
const doctor={id:'d',name:'医生甲',hospitalId:'h',hospitalName:'校医院',onDuty:false}
const slot={doctorId:'d',hospitalId:'h',date:today,start:'11:00',end:'12:00',status:'开放',capacity:4,reserved:0}
const input={
  doctors:[doctor,{...doctor,id:'e',name:'医生乙',onDuty:true,visit:{location:'东区'}}],
  today,time:'10:00',appointments:[{scheduleId:'mine',status:'待确认'}],
  schedules:[
    {...slot,id:'past',end:'09:30'},{...slot,id:'mine'},{...slot,id:'full',reserved:4},
    {...slot,id:'closed',status:'关闭'},{...slot,id:'other',hospitalId:'other'},
    {...slot,id:'ok',checkinLocation:'西区'}
  ]
}
test('医生签到、可预约排班及本人的已约时段分开判断',()=>{
  assert.deepEqual(doctorChoices({...input,onlyDuty:true}).map(d=>d.doctor.id),['e'])
  assert.deepEqual(doctorChoices({...input,onlyDuty:true,onlyBookable:true}),[])
  const choices=doctorChoices({...input,search:' 西区 ',onlyBookable:true})
  assert.deepEqual(choices[0].slots.map(s=>s.id),['ok'])
  assert.deepEqual(bookingQuery(choices[0].doctor,choices[0].slots[0]),{hospital:'h',doctor:'d',schedule:'ok'})
  assert.deepEqual(doctorChoices({...input,onlyBookable:true,time:'12:00'}),[])
  assert.deepEqual(doctorChoices({...input,hospital:'other'}),[])
})
test('按院外医院查找外聘医生，预约跳转只携带该医生的校内科室和校内排班',()=>{
  const visiting={...doctor,externalHospitalName:'协作医院',externalHospitalId:'other'}
  const options={...input,doctors:[visiting,input.doctors[1]],search:'协作医院'}
  const result=doctorChoices(options)
  assert.equal(result.length,1)
  assert.deepEqual(result[0].slots.map(s=>s.id),['ok'])
  assert.deepEqual(bookingQuery(result[0].doctor,result[0].slots[0]),{hospital:'h',doctor:'d',schedule:'ok'})
  assert.deepEqual(doctorChoices({...options,hospital:'other'}),[])
})
test('学生与医生分别使用自身导航，管理端保留网页入口',()=>{
  assert.equal(tabs.admin,undefined)
  assert.ok(tabs.student.some(([page])=>page==='appointments'))
  assert.ok(!tabs.student.some(([page])=>page==='review'))
  for (const role of ['doctor','student']) {
    assert.equal(tabs[role].length,5)
    const [target,label,,related]=tabs[role].at(-1)
    assert.deepEqual([target,label],['account','我的'])
    assert.ok(related.includes(role==='doctor'?'attendance':'profile'))
  }
})
test('风险变化仅与本人的前一次同类评分比较，隔离预置记录、不同量表与空分数',()=>{
  const current={id:'b',date:today,score:68,studentId:'s',rule:'r'}
  const preceding={...current,id:'a',date:'2026-12-16',score:60}
  const entries=[current,preceding,{...preceding,id:'c',studentId:'t'},{...preceding,id:'e',isSimulated:true},
    {...preceding,id:'f',score:null},{...preceding,id:'g',rule:'other'},{...preceding,id:'h',questionSnapshot:[{scoring:{weight:1}}]}]
  const history=comparableHistory(entries,current)
  assert.deepEqual(history,[preceding,current])
  assert.equal(scoreChange(history,preceding),'')
  assert.equal(scoreChange(history,current),'较上次同类评估上升8 分')
  assert.deepEqual(comparableHistory(entries,null),[])
})

test('体检日历与医生名片只返回有效校内排班，按日期和时间排列',()=>{
  const state={hospitals:[{id:'h',enabled:true,kind:'campus'},{id:'other',enabled:true,kind:'external'}],
    examTypes:[{id:'t',enabled:true}],users:[{id:'d',enabled:true,hospitalId:'h'}],
    schedules:[{id:'later',date:'2026-12-19'},{id:'earlier'},{id:'past',date:'2026-12-16'},
      {id:'external',hospitalId:'other',doctorId:null},{id:'missing',doctorId:'gone'},{id:'noType',typeId:'bad'}]
      .map(values=>({...slot,typeId:'t',...values}))}
  assert.deepEqual(openCampusSchedules(state,today).map(s=>s.id),['earlier','later'])
})
