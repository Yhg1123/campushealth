// 【前端测试】【体检分工】核对个人与小组排班、组员待办和组长汇总条件。
import test from 'node:test'
import assert from 'node:assert/strict'
import {examTask} from '../src/appointment-utils.mjs'
import {buildBookingBoard} from '../src/booking-board.mjs'
import {checkupGuide} from '../src/checkup-guide.mjs'

const team={name:'入学一组',members:[{doctorId:'a',labels:['身高','体重']},{doctorId:'b',labels:['口腔科']}]}
const slot={id:'group',hospitalId:'h',typeId:'t',doctorId:'a',start:'09:00',end:'10:00',team}

test('同一医生在不同组别和个人排班的时段保持独立',()=>{
 const single={...slot,id:'individual',team:null,start:'10:00',end:'11:00'}
 const other={...slot,id:'other',team:{...team,name:'入学二组'},start:'12:00',end:'13:00'}
 const board=buildBookingBoard([slot,single,other])
 assert.equal(board.rows.length,3)
 assert.deepEqual(board.rows.map(r=>r.cells.flat()[0].id),['group','individual','other'])
 assert.equal(examTask({},single,'a'),null)
})

test('已提交分项的组员不再显示待办，只有全员提交后组长才能审核',()=>{
 const ap={submittedDoctors:['a']}
 assert.equal(examTask(ap,slot,'a').waiting,true)
 assert.equal(examTask(ap,slot,'b').action,'录入本人项目')
 assert.equal(examTask(ap,slot,'c'),null)
 ap.submittedDoctors.push('b')
 assert.equal(examTask(ap,slot,'a').action,'审核并归档')
 assert.equal(examTask(ap,slot,'b').waiting,true)
 assert.equal(examTask({needsCorrection:true,hasExamDraft:true},slot,'b').action,'修正本人项目')
})

test('预约指引保留预约时组别，排班预览使用当前分工',()=>{
 const directory={hospitals:[],examTypes:[],users:[]}
 const guide=checkupGuide(directory,slot)
 assert.deepEqual(guide.team,team)
 const next={...slot,team:null}
 assert.equal(checkupGuide(directory,next,{guide}).team.name,team.name)
 assert.equal(checkupGuide(directory,next).team,null)
})
