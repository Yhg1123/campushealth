// 【后端测试】【智能候诊】接口测试覆盖候诊授权、医生交接、异常恢复和重试。
import assert from 'node:assert/strict'

export async function testAssistant({student,other,doctor,fixture,databaseQuery,schema,mark,restart}){
 const delay=ms=>new Promise(done=>setTimeout(done,ms))
 const wait=async(fn,label)=>{const until=Date.now()+35000;while(Date.now()<until){const value=await fn();if(value)return value;await delay(250)}throw Error('AI scenario timed out: '+label)}
 const read=async id=>(await student.get()).consultations.find(c=>c.id===id)
 const aiCount=c=>c.messages.filter(m=>m.sender==='AI助手').length
 const created=await student.post('/consultations',{subject:'AI候诊隔离验证',content:'课程测试：运动后不适，姓名翁子衡，账号DEMO-S001，测试联系方式13800000000。',aiEnabled:true})
 let c=await wait(async()=>{const c=await read(created.id);return aiCount(c)===1&&c},'first response')
 assert.equal(c.status,'待接诊');assert.ok(!c.doctorId);assert.equal(c.messages.at(-1).senderId,null);assert.equal(c.messages.at(-1).provider,'DeepSeek');assert.equal(c.aiBrief,undefined)
 assert.match(c.messages.at(-1).content,/3）目前还有其他不适吗？\n\n若方便，/,'候诊回复应保留分段')
 const upstream=fixture.calls.find(call=>call.messages.at(-1).content.includes('运动后不适')).messages.at(-1).content
 for(const identifier of ['翁子衡','DEMO-S001','13800000000'])assert.ok(!upstream.includes(identifier),'Identifier must be redacted')
 assert.ok(!(await other.get()).consultations.some(item=>item.id===c.id));await other.put('/ai/consultations/'+c.id+'/assistant',{enabled:false},403);await other.post('/ai/consultations/'+c.id+'/assistant/retry',{},403);await doctor.put('/ai/consultations/'+c.id+'/assistant',{enabled:false},403);await student.put('/ai/doctor-presence',{available:true},403)
 assert.ok((await doctor.get()).consultations.find(item=>item.id===c.id).aiBrief.text)
 mark('AI候诊主动授权、身份脱敏、独立AI消息及医生交接摘要权限隔离')

 await doctor.post('/consultations/'+c.id+'/accept')
 assert.equal((await read(c.id)).assistant.doctorOnline,false,'未签到时接诊不能让学生误以为在线')
 await doctor.post('/doctor-attendance/check-in',{location:'隔离测试诊室',endTime:'23:59'})
 const shift=(await doctor.get()).doctorAttendance.current
 assert.equal((await read(c.id)).assistant.doctorOnline,true)
 await student.post('/consultations/'+c.id+'/messages',{content:'补充：大约持续一天，等待医生进一步了解。',sender:'doctor'})
 await delay(8500);assert.equal(aiCount(await read(c.id)),1);assert.equal((await read(c.id)).messages.at(-1).sender,'学生')
 await databaseQuery(`UPDATE ${schema}.doctor_presence SET last_seen=DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 100 SECOND) WHERE doctor_id='D001'`)
 await wait(async()=>aiCount(await read(c.id))===2,'presence expiry')
 await doctor.put('/ai/doctor-presence',{available:false});assert.equal((await doctor.get()).doctorPresence.available,false)
 mark('医生在线时暂停AI，心跳失效与暂时离开状态驱动自动候诊')

 await student.post('/consultations/'+c.id+'/messages',{content:'AI_FIXTURE_SLOW_HANDOFF：等待期间补充信息。'})
 await wait(()=>fixture.calls.some(call=>call.messages.at(-1).content.includes('AI_FIXTURE_SLOW_HANDOFF')),'inflight handoff')
 await doctor.put('/ai/doctor-presence',{available:true});await wait(async()=>(await read(c.id)).assistant.status==='handed_off','handoff result');assert.equal(aiCount(await read(c.id)),2)
 await doctor.post('/doctor-attendance/'+shift.id+'/check-out',{version:shift.version})
 assert.equal((await read(c.id)).assistant.doctorOnline,false)
 await doctor.put('/ai/doctor-presence',{})
 await wait(async()=>aiCount(await read(c.id))===3,'checkout resumes waiting assistant')
 await doctor.post('/consultations/'+c.id+'/messages',{content:'隔离测试签退后补充说明。'})
 assert.equal((await read(c.id)).assistant.doctorOnline,false)
 mark('学生端接诊状态跟随医生签到签退，签退后候诊恢复，心跳和补充回复不能自动上线')
 const slow=await student.post('/consultations',{subject:'关闭AI的并发验证',content:'AI_FIXTURE_SLOW_OFF',aiEnabled:true})
 await wait(()=>fixture.calls.some(call=>call.messages.at(-1).content.includes('AI_FIXTURE_SLOW_OFF')),'inflight disable');await student.put('/ai/consultations/'+slow.id+'/assistant',{enabled:false});await wait(async()=>(await read(slow.id)).assistant.status==='skipped','disabled result');assert.equal(aiCount(await read(slow.id)),0)
 await student.put('/ai/consultations/'+slow.id+'/assistant',{enabled:true});await wait(async()=>aiCount(await read(slow.id))===1,'re-enabled response');assert.equal(Number(await databaseQuery(`SELECT COUNT(*) FROM ${schema}.consultation_ai_runs WHERE consultation_id='${slow.id}'`)),1)
 const closed=await student.post('/consultations',{subject:'结束问诊的并发验证',content:'AI_FIXTURE_SLOW_CLOSE',aiEnabled:true})
 await wait(()=>fixture.calls.some(call=>call.messages.at(-1).content.includes('AI_FIXTURE_SLOW_CLOSE')),'inflight close');await doctor.post('/consultations/'+closed.id+'/accept');await doctor.post('/consultations/'+closed.id+'/close',{summary:'隔离测试医生核对后结束。'});await wait(async()=>(await read(closed.id)).assistant.status==='skipped','closed result');assert.equal(aiCount(await read(closed.id)),0)
 await doctor.post('/consultations/'+c.id+'/close',{summary:'隔离测试医生核对后归档，AI交接不自动作为病历。'})
 mark('AI生成期间医生接管、学生关闭或问诊结束不追加旧回复，重新开启可恢复')

 const failed=await student.post('/consultations',{subject:'AI失败保留与重试验证',content:'AI_FIXTURE_FAIL',aiEnabled:true})
 await wait(async()=>(await read(failed.id)).assistant.status==='failed','provider error');c=await read(failed.id);assert.equal(aiCount(c),0);assert.match(c.assistant.error,/暂时不可用/);assert.equal(c.messages[0].content,'AI_FIXTURE_FAIL')
 await student.post('/ai/consultations/'+failed.id+'/assistant/retry',{},409);await delay(6000);await student.post('/ai/consultations/'+failed.id+'/assistant/retry',{});await wait(async()=>{const c=await read(failed.id);return c.assistant.status==='failed'&&c.assistant.attempts===2},'retry error')
 const off=await student.post('/consultations',{subject:'未授权AI不会发送',content:'AI_CONSENT_OFF'})
 await delay(7000);assert.equal((await read(off.id)).aiEnabled,false);assert.ok(!fixture.calls.some(call=>call.messages.at(-1).content.includes('AI_CONSENT_OFF')))
 assert.equal(Number(await databaseQuery(`SELECT COUNT(*) FROM ${schema}.consultation_ai_runs WHERE consultation_id='${created.id}' AND status='done'`)),3)
 const persisted=await student.post('/consultations',{subject:'AI队列重启恢复',content:'课程测试：服务重启后继续整理候诊信息。',aiEnabled:true});await restart();await wait(async()=>aiCount(await read(persisted.id))===1,'queue restart');await student.post('/consultations/'+persisted.id+'/withdraw',{})
 mark('AI提供商失败可恢复重试、消息不丢失、同一消息不重复回复、未授权不调用及重启续处理')
}
