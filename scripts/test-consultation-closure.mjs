// 【后端测试】【问诊复核】学生结束、医生复核、三端可见性与并发冲突。
import assert from 'node:assert/strict'

export async function testConsultationClosure({s1,s2,d1,d2,admin,mark}){
 const read=async (client,id)=>(await client.get()).consultations.find(c=>c.id===id)
 const open=async()=> (await s1.post('/consultations',{subject:'学生结束问诊联测',content:'保留这条初始消息。'})).id
 const id=await open(),path='/consultations/'+id
 const close=path+'/student-close',review=path+'/closure-review'
 const version=(await read(s1,id)).version
 await s2.post(close,{version},403)
 await d1.post(close,{version},403)
 await s1.post(close,{version})
 const ended=await read(s1,id)
 assert.ok(ended.studentEndedAt)
 assert.equal(ended.status,'已结束')
 assert.ok(!ended.closureReviewerId&&!ended.closureDecision&&!ended.aiEnabled)
 await s1.post(close,{version},409)
 await s1.post(path+'/messages',{content:'已关闭'},409)
 await s1.post(path+'/withdraw',{},409)
 await d1.post(path+'/accept',{},409)
 assert.equal((await read(d1,id)).messages.length,1)
 assert.ok((await read(d2,id)).studentEndedAt)
 assert.ok((await read(admin,id)).studentEndedAt)
 assert.ok(!(await read(s2,id)))
 const decision={decision:'建议复诊',note:'请带上近期检查结果到校医院复诊。'}
 await s1.post(review,decision,403)
 await admin.post(review,decision,403)
 await d1.post(review,{decision:'建议复诊'},400)
 await d1.post(review,{decision:'其他选项'},400)
 const results=await Promise.all([d1,d2].map(async doc=>{
  try{await doc.post(review,decision);return doc}
  catch(e){assert.match(e.message,/409/);return null}
 }))
 assert.equal(results.filter(Boolean).length,1)
 const reviewer=results.find(Boolean)
 const done=await read(s1,id)
 assert.equal(done.closureReviewerId,reviewer.user.id)
 assert.equal(done.closureNote,decision.note)
 assert.ok(done.closureReviewedAt&&!done.doctorId&&!done.summary)
 assert.equal((await read(admin,id)).closureDecision,decision.decision)
 assert.equal((await read(reviewer,id)).closureDecision,decision.decision)
 assert.ok(!(await read(reviewer===d1?d2:d1,id)))
 assert.ok(!(await s1.get()).records.some(r=>r.sourceId===id))
 mark('待接诊学生结束后保留消息，复核并发仅一人成功，三端同步建议且不伪造病历')
 const accepted=await open(),prefix='/consultations/'+accepted
 const stale=(await read(s1,accepted)).version
 await d1.post(prefix+'/accept')
 await d1.post(prefix+'/messages',{content:'请补充。'})
 await s1.post(prefix+'/student-close',{version:stale},409)
 await s1.post(prefix+'/student-close',{version:(await read(s1,accepted)).version})
 assert.ok(!(await read(d2,accepted)))
 await d2.post(prefix+'/closure-review',decision,403)
 await d1.post(prefix+'/close',{summary:'不能重复结束'},409)
 await d1.post(prefix+'/closure-review',{decision:'暂不需要复诊'})
 assert.equal((await read(s1,accepted)).closureDecision,'暂不需要复诊')
 await d1.post(prefix+'/closure-review',decision,409)
 mark('进行中学生结束前校验最新消息，仅原接诊医生可复核，复核后不允许重复修改')
}
