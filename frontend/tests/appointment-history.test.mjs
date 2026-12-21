import test from 'node:test'
import assert from 'node:assert/strict'
import {appointmentWindow} from '../src/appointment-utils.mjs'
import {checkupGuide} from '../src/checkup-guide.mjs'

const guide={date:'2026-12-09',start:'08:30',end:'11:30'}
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
