// 【前端测试】【体检预约】验证改期可选范围、历史进度与新旧预约关联。
import test from 'node:test'
import assert from 'node:assert/strict'
import {appointmentWindow,appointmentSteps,rescheduleChoices} from '../src/appointment-utils.mjs'
import {checkupGuide} from '../src/checkup-guide.mjs'

const guide={date:'2026-12-09',start:'08:30',end:'11:30'}
test('改期忽略将被替换的时段，仍检查本人其他预约、余号、开始时间与科室项目',()=>{
 const slot={...guide,id:'old',typeId:'t',hospitalId:'h',status:'开放',capacity:2,reserved:1}
 const a={id:'a',scheduleId:slot.id,slot,status:'待确认'}
 const next={...slot,id:'next',start:'09:00'}
 const slots=[slot,next,{...next,hospitalId:'h2'},{...next,typeId:'t2'},{...next,reserved:2}]
 const choices=(time,others=[])=>rescheduleChoices(a,slots,[a,...others],guide.date,time)
 assert.deepEqual(choices('08:59:59'),[next])
 assert.deepEqual(choices('09:00:00'),[])
 assert.deepEqual(choices('08:50',[{...a,id:'b',scheduleId:'b',status:'已完成'}]),[])
 assert.equal(appointmentWindow({...a,status:'已确认'},guide,slot,'2026-12-08','18:00:01').canReschedule,false)
 assert.equal(appointmentWindow({...a,isSimulated:true},guide,slot,'2026-12-08','12:00').canReschedule,false)
})
test('进度保留真实报到与归档时间，直接核验不虚构报到，终止后没有待办节点',()=>{
 const history={createdAt:'08:00',confirmedAt:'08:10',arrivedAt:'08:30',archivedAt:'09:40',status:'已完成'}
 assert.deepEqual(appointmentSteps(history).map(s=>s.at),['08:00','08:10','08:30','09:40'])
 assert.equal(appointmentSteps({...history,checkedInAt:'08:20'})[2].at,'08:20')
 for(const status of ['已过期','未到检','已取消','已拒绝','已改期']){
   const steps=appointmentSteps({status,createdAt:'07:00',closedAt:'11:30'})
   assert.equal(steps.at(-1).label,status)
   assert.equal(steps.at(-1).at,'11:30')
   assert.ok(steps.every(s=>s.state==='done'||s.state==='closed'))
 }
})
test('已确认预约在前一天18点整仍可取消，超过一秒后仅显示联系调整',()=>{
 const a={status:'已确认'}
 assert.equal(appointmentWindow(a,guide,{},'2026-12-08','18:00:00').canCancel,true)
 const late=appointmentWindow(a,guide,{},'2026-12-08','18:00:01')
 assert.equal(late.canCancel,false);assert.equal(late.cancellationClosed,true)
 assert.equal(late.upcoming,true)
})
test('时段结束仅改变展示提示，不将未归档的预约标为完成或取消',()=>{
 const a={status:'已确认'}
 assert.equal(appointmentWindow(a,guide,{},guide.date,'11:29:59').upcoming,true)
 const ended=appointmentWindow(a,guide,{},guide.date,'11:30:00')
 assert.equal(ended.ended,true);assert.equal(ended.upcoming,false);assert.equal(ended.active,true)
 assert.equal(a.status,'已确认')
 assert.equal(appointmentWindow({status:'待确认'},guide,{},'2026-12-10','10:00').canCancel,false)
 for(const status of ['已取消','已完成'])assert.equal(appointmentWindow({status},guide,{},'2026-12-01','10:00').canCancel,false)
})
test('保存的地点和时段不被后台资料覆盖，取消期限按后端使用的当前排班计算',()=>{
 const saved={...guide,typeName:'预约时项目',checkinLocation:'预约时报到地点'}
 const a={status:'已确认',guide:saved}
 const schedule={date:'2026-12-12',typeId:'TYPE',checkinLocation:'更新后地点'}
 const resolved=checkupGuide({hospitals:[],examTypes:[{id:'TYPE',name:'更新后项目'}],users:[]},schedule,a)
 assert.equal(resolved,saved)
 assert.equal(appointmentWindow(a,resolved,schedule,'2026-12-10','09:00').canCancel,true)
 assert.equal(appointmentWindow(a,resolved,schedule,'2026-12-10','09:00').cancelDeadline,'2026-12-11 18:00:00')
})
