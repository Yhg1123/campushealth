// 【后端测试】【性能测试】创建独立学生会话，集中读取工作台并核对归属和响应时间。
import {isolatedEnvironment} from './test-environment.mjs'
import {databaseQuery} from './database.mjs'
import {root} from './build.mjs'
import {writeFile,mkdir} from 'node:fs/promises'
import {join} from 'node:path'
import assert from 'node:assert/strict'
import http from 'node:http'

let environment
const count=500,loginTimes=[],browseTimes=[]
const agents=Array.from({length:count},()=>new http.Agent({keepAlive:true,maxSockets:1}))
function request(url,{method='GET',body,cookie,agent}={}){
 return new Promise((done,reject)=>{
  const bytes=body?Buffer.from(JSON.stringify(body)):null
  const req=http.request(url,{method,agent,headers:{...(cookie?{Cookie:cookie}:{}),...(bytes?{'Content-Type':'application/json','Content-Length':bytes.length}:{})}},response=>{
   let text='';response.setEncoding('utf8');response.on('data',chunk=>text+=chunk)
   response.on('end',()=>{try{done({status:response.statusCode,body:JSON.parse(text),cookie:response.headers['set-cookie']?.[0]?.split(';')[0]})}catch(error){reject(error)}})
   response.on('error',reject)
  })
  req.setTimeout(30000,()=>req.destroy(Error('Request timed out')));req.on('error',reject);req.end(bytes)
 })
}
const percentile=(values,p)=>[...values].sort((a,b)=>a-b)[Math.ceil(values.length*p)-1]
async function pool(items,concurrency,work){let index=0,failure;await Promise.all(Array.from({length:concurrency},async()=>{while(index<items.length&&!failure){const at=index++;try{await work(items[at],at)}catch(error){failure=error}}}));if(failure)throw failure}
try{
 environment=await isolatedEnvironment();const schema=environment.database;assert.match(schema,/^campus_health_test_[0-9a-f]+$/)
 const hash=await databaseQuery(`SELECT password_hash FROM ${schema}.sys_users WHERE id='S001'`)
 const ids=Array.from({length:count},(_,i)=>'LOAD'+String(i+1).padStart(4,'0'))
 await databaseQuery(`INSERT INTO ${schema}.sys_users(id,username,password_hash,role,name,department,phone,enabled) VALUES `+ids.map(id=>`('${id}','${id}','${hash}','student','压力测试学生${id.slice(4)}','压力测试班','未填写',TRUE)`).join(',')+`; INSERT INTO ${schema}.student_profiles(user_id) VALUES `+ids.map(id=>`('${id}')`).join(','))
 const sessions=new Array(count),url=environment.url+'api'
 await pool(ids,12,async(id,index)=>{const start=performance.now();const response=await request(url+'/auth/login',{method:'POST',body:{username:id,password:'Campus@2026'},agent:agents[index]});assert.equal(response.status,200,JSON.stringify(response.body));assert.equal(response.body.user.id,id);sessions[index]=response.cookie;loginTimes.push(performance.now()-start);if(loginTimes.length%100===0)console.log(`已登录 ${loginTimes.length}/${count} 个独立账号`)})
 assert.equal(Number(await databaseQuery(`SELECT COUNT(*) FROM ${schema}.auth_sessions WHERE user_id LIKE 'LOAD%'`)),count)
 console.log('开始500并发浏览，代理监听状态：'+environment.proxy.listening)
 const started=performance.now()
 // 【后端测试】【工作台】同时读取学生工作台，检查返回的资料归属并记录响应时间。
 await Promise.all(sessions.map(async(cookie,index)=>{const start=performance.now();const response=await request(url+'/workspace',{cookie,agent:agents[index]});const body=response.body;assert.equal(response.status,200);assert.equal(body.currentUser.id,ids[index]);assert.equal(body.profile.id,ids[index]);assert.equal(body.users.filter(u=>u.role==='学生').length,1);browseTimes.push(performance.now()-start)}))
 const report={executedAt:new Date().toISOString(),database:'MySQL 8',isolatedSchema:true,accounts:count,simultaneousSessions:count,loginConcurrency:12,browseConcurrentRequests:count,requestsSucceeded:count,login:{p975Ms:Math.round(percentile(loginTimes,.975)),maxMs:Math.round(Math.max(...loginTimes))},browse:{p975Ms:Math.round(percentile(browseTimes,.975)),maxMs:Math.round(Math.max(...browseTimes)),totalMs:Math.round(performance.now()-started)},errors:0}
 await mkdir(join(root,'backend','target'),{recursive:true});await writeFile(join(root,'backend','target','load-report.json'),JSON.stringify(report,null,2));console.log(JSON.stringify(report,null,2))
 assert.ok(report.browse.p975Ms<=2000,'500并发浏览的97.5分位超过2秒，需要继续优化');assert.ok(report.browse.maxMs<=5000,'高峰最长响应超过5秒，需要继续优化')
 console.log('PASS 500个真实登录会话与500并发工作页面请求')
}catch(error){console.error(error.message,error.code||error.cause?.code||'',error.cause?.message||'');process.exitCode=1}finally{agents.forEach(agent=>agent.destroy());await environment?.close()}
