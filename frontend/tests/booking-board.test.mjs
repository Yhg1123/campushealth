// 【前端测试】【体检预约】验证时段总览保留不同医生、时间与地点的独立名额。
import test from 'node:test'
import assert from 'node:assert/strict'
import {buildBookingBoard} from '../src/booking-board.mjs'

test('时段总览保留每条实际排班，不合并不同医生或报到地点的名额',()=>{
 const base={hospitalId:'H1',typeId:'T1',doctorId:'D1',checkinLocation:'一楼',start:'08:30:00',end:'11:30:00'}
 const slots=[{...base,id:'S1'},{...base,id:'S2',doctorId:'D2'},{...base,id:'S3',checkinLocation:'二楼'},{...base,id:'S4'}]
 const board=buildBookingBoard(slots)
 assert.equal(board.rows.length,3)
 assert.deepEqual(board.rows[0].cells[0].map(s=>s.id),['S1','S4'])
 assert.equal(board.rows[0].cells[0][0],slots[0])
 assert.equal(board.rows.flatMap(r=>r.cells.flat()).length,slots.length)
})
test('按实际时间区间排列列头，未配置的交叉时段保持为空',()=>{
 const board=buildBookingBoard([{id:'P',hospitalId:'H1',typeId:'T1',start:'14:00',end:'16:30'},{id:'M',hospitalId:'H2',typeId:'T2',start:'08:30',end:'11:30'}])
 assert.deepEqual(board.times,['08:30–11:30','14:00–16:30'])
 assert.deepEqual(board.rows[0].cells[0],[])
 assert.equal(board.rows[0].cells[1][0].id,'P')
 assert.deepEqual(board.rows[1].cells[1],[])
 assert.deepEqual(buildBookingBoard([]),{times:[],rows:[]})
})
