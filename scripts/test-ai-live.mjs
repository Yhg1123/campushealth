// 【前端测试】【智能候诊】显式运行真实模型联调，与使用本地服务替身的常规回归分开。
import assert from 'node:assert/strict'
import {mkdir,writeFile} from 'node:fs/promises'
import {join} from 'node:path'
import {root} from './build.mjs'
import {isolatedEnvironment} from './test-environment.mjs'

// One real provider call with synthetic text; never writes to the business schema.
let environment
try{
 environment=await isolatedEnvironment({liveAi:true})
 const api=environment.url+'api',delay=ms=>new Promise(done=>setTimeout(done,ms))
 async function client(username){
  const response=await fetch(api+'/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({username,password:'Campus@2026'})});assert.equal(response.status,200)
  const session=await response.json(),cookie=response.headers.getSetCookie()[0].split(';')[0]
  return async(path,body)=>{const response=await fetch(api+path,{method:body===undefined?'GET':'POST',headers:{Cookie:cookie,'X-CSRF-Token':session.csrfToken,'Content-Type':'application/json'},...(body===undefined?{}:{body:JSON.stringify(body)})});const data=await response.json();assert.equal(response.status,200,data.message);return data}
 }
 const student=await client('DEMO-S001'),status=await student('/ai/status');assert.equal(status.configured,true)
 const created=await student('/consultations',{subject:'课程功能验证：AI候诊',content:'仅为功能验证，不是真实患者资料：希望了解就诊前应如何整理运动后轻微不适的时间、变化和相关情况，等待校医院医生进一步了解。',aiEnabled:true})
 let consultation
 for(let i=0;i<90;i++){consultation=(await student('/workspace')).consultations.find(c=>c.id===created.id);if(consultation.assistant.status==='failed')throw Error(consultation.assistant.error);if(consultation.messages.some(m=>m.sender==='AI助手'))break;await delay(1000)}
 const reply=consultation.messages.find(m=>m.sender==='AI助手');assert.ok(reply,'Real DeepSeek reply timed out');assert.equal(reply.provider,'DeepSeek');assert.equal(reply.senderId,null);assert.match(reply.content,/尚未经医生审核/);assert.equal(consultation.aiBrief,undefined)
 const doctor=await client('DEMO-D001'),brief=(await doctor('/workspace')).consultations.find(c=>c.id===created.id).aiBrief;assert.ok(brief.text)
 const report={executedAt:new Date().toISOString(),provider:'DeepSeek',model:status.model,isolatedDatabase:true,syntheticInputOnly:true,replyReceived:true,replyCharacters:reply.content.length,doctorBriefReceived:true,studentCannotReadBrief:true,aiSenderSeparate:true,errors:[]}
 await mkdir(join(root,'backend','target'),{recursive:true});await writeFile(join(root,'backend','target','ai-live-report.json'),JSON.stringify(report,null,2));console.log(JSON.stringify(report))
}catch(error){console.error('真实AI验证失败：'+error.message);process.exitCode=1}finally{await environment?.close()}
