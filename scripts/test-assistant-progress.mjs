// 【后端测试】【智能候诊】接口测试核对流式生成期间的渐进显示和结束状态。
import assert from 'node:assert/strict'
export async function testAssistantProgress({student,other,doctor,port,mark}){
 const delay=ms=>new Promise(done=>setTimeout(done,ms))
 const wait=async(fn,label)=>{for(let i=0;i<160;i++){const value=await fn();if(value)return value;await delay(200)}throw Error('AI progress timeout: '+label)}
 const read=async id=>(await student.get()).consultations.find(c=>c.id===id)
 const progress=id=>student.get('/ai/consultations/'+id+'/progress')
 const c=await student.post('/consultations',{subject:'流式回复与进度验证',content:'AI_FIXTURE_STREAM_SLOW',aiEnabled:true})
 const partial=await wait(async()=>{const p=await progress(c.id);return p.stage==='generating'&&p.text.length>3&&p},'partial public reply')
 assert.equal((await read(c.id)).messages.filter(m=>m.sender==='AI助手').length,0,'未完成的流式内容不写入正式对话')
 assert.ok(!JSON.stringify(partial).includes('PRIVATE_INTERNAL_REASONING'));assert.ok(!JSON.stringify(partial).includes('doctorBrief'));assert.ok(!JSON.stringify(partial).includes('主诉与时间线'))
 await other.request('/ai/consultations/'+c.id+'/progress',{expect:403})
 assert.equal((await fetch(`http://127.0.0.1:${port}/api/ai/consultations/${c.id}/progress`)).status,401)
 const visibleToDoctor=await doctor.get('/ai/consultations/'+c.id+'/progress');assert.ok(!JSON.stringify(visibleToDoctor).includes('PRIVATE_INTERNAL_REASONING'))
 await wait(async()=>(await read(c.id)).messages.some(m=>m.sender==='AI助手'),'complete saved reply')
 assert.equal((await progress(c.id)).stage,'done');assert.equal((await progress(c.id)).text,'')
 mark('AI真实流式回复在完成前可读取，进度权限隔离，不泄露思考内容或医生交接摘要')
 for(const marker of ['AI_FIXTURE_STREAM_TRUNCATED','AI_FIXTURE_STREAM_BROKEN']){
  const broken=await student.post('/consultations',{subject:'不完整流式回复验证',content:marker,aiEnabled:true})
  await wait(async()=>(await read(broken.id)).assistant.status==='failed',marker)
  assert.equal((await read(broken.id)).messages.filter(m=>m.sender==='AI助手').length,0);assert.equal((await progress(broken.id)).text,'')
 }
 const off=await student.post('/consultations',{subject:'流式生成取消验证',content:'AI_FIXTURE_STREAM_SLOW_CANCEL',aiEnabled:true})
 await wait(async()=>(await progress(off.id)).text.length>3,'cancel in flight')
 await student.put('/ai/consultations/'+off.id+'/assistant',{enabled:false});assert.equal((await progress(off.id)).stage,'idle');assert.equal((await progress(off.id)).text,'')
 await wait(async()=>(await read(off.id)).assistant.status==='skipped','cancelled stream discarded');assert.equal((await read(off.id)).messages.filter(m=>m.sender==='AI助手').length,0)
 mark('截断或中断的流式回复不归档，关闭AI立即停止展示且不会追加残缺消息')
}
