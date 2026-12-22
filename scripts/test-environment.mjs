// 【前后端测试】【隔离环境】为浏览器及负载测试准备临时库、后端和预览代理，结束后释放资源。
import {localSettings} from './backend.mjs'
import {startAiTestProvider} from './ai-test-provider.mjs'
import {spawn} from 'node:child_process'
import {openSync,closeSync} from 'node:fs'
import {mkdir} from 'node:fs/promises'
import {join} from 'node:path'
import {randomBytes} from 'node:crypto'
import net from 'node:net'
import assert from 'node:assert/strict'
import {root,jar,buildBackend,buildFrontend} from './build.mjs'
import {ensureDatabase,databaseQuery} from './database.mjs'
import {createPreviewServer} from '../frontend/scripts/serve.mjs'

const delay=ms=>new Promise(done=>setTimeout(done,ms))
async function available(port){return new Promise(done=>{const s=net.createServer();s.on('error',()=>done(false));s.listen(port,'127.0.0.1',()=>s.close(()=>done(true)))})}
export async function isolatedEnvironment({liveAi=false,initialPassword='Campus@2026'}={}){
 const database=await ensureDatabase();await buildBackend();await buildFrontend()
 const name='campus_health_test_'+randomBytes(6).toString('hex');assert.match(name,/^campus_health_test_[0-9a-f]+$/)
 let backend,proxy,fixture,created=false
 async function close(){if(fixture)await fixture.close();if(proxy)await new Promise(done=>proxy.close(done));if(backend&&backend.exitCode===null){backend.kill();for(let i=0;i<40&&backend.exitCode===null;i++)await delay(100)}if(created){assert.match(name,/^campus_health_test_[0-9a-f]+$/);await databaseQuery(`REVOKE ALL PRIVILEGES ON ${name}.* FROM 'campus_health'@'127.0.0.1'; DROP DATABASE ${name}`)}}
 try{
  await databaseQuery(`CREATE DATABASE ${name} CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; GRANT ALL PRIVILEGES ON ${name}.* TO 'campus_health'@'127.0.0.1'`);created=true
  if(!liveAi)fixture=await startAiTestProvider();
  const settings=liveAi?await localSettings():{};
  const aiEnvironment=liveAi?{DEEPSEEK_API_KEY:process.env.DEEPSEEK_API_KEY||settings.DEEPSEEK_API_KEY||'',DEEPSEEK_BASE_URL:settings.DEEPSEEK_BASE_URL||'https://api.deepseek.com',DEEPSEEK_MODEL:settings.DEEPSEEK_MODEL||'deepseek-flash',CAMPUS_AI_TEST_MODE:'false'}:{DEEPSEEK_API_KEY:'isolated-ai-fixture',DEEPSEEK_BASE_URL:fixture.url,DEEPSEEK_MODEL:'fixture-chat',CAMPUS_AI_TEST_MODE:'true'};
  if(liveAi&&!aiEnvironment.DEEPSEEK_API_KEY)throw Error('本机尚未配置 DeepSeek 密钥。');
  let apiPort,frontPort;for(let p=18080;p<18100;p++)if(await available(p)){apiPort=p;break}for(let p=5173;p<=5183;p++)if(await available(p)){frontPort=p;break}assert.ok(apiPort&&frontPort)
  await mkdir(join(root,'frontend','test-results'),{recursive:true});const log=openSync(join(root,'frontend','test-results','backend.log'),'a')
  try{backend=spawn('java',['-Dfile.encoding=UTF-8','-Duser.timezone=Asia/Shanghai','-jar',jar],{cwd:root,windowsHide:true,stdio:['ignore',log,log],env:{...process.env,CAMPUS_API_PORT:String(apiPort),CAMPUS_MEDIA_ROOT:join(root,'frontend','test-results',name,'media'),CAMPUS_DB_URL:`jdbc:mysql://127.0.0.1:${database.port}/${name}?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true`,CAMPUS_DB_USER:database.user,CAMPUS_DB_PASSWORD:database.password,CAMPUS_INITIAL_PASSWORD:initialPassword,CAMPUS_PROJECT_ID:'ui-integration',CAMPUS_HEALTH_INSTANCE:name,...aiEnvironment}})}finally{closeSync(log)}
  let ready=false;for(let i=0;i<120;i++){if(backend.exitCode!==null)throw Error('UI测试后端启动失败。');try{const healthResponse=await fetch(`http://127.0.0.1:${apiPort}/api/health`,{signal:AbortSignal.timeout(900)});if(healthResponse.ok){const health=await healthResponse.json();if(health.instanceId===name&&health.pid===backend.pid){ready=true;break}}}catch{}await delay(300)}assert.ok(ready,'UI测试服务启动超时')
  // 为独立浏览器测试保留一条到场后等待补录结果的历史预约。
  await databaseQuery("UPDATE "+name+".appointments SET arrived_at=NOW(),arrived_by='D001' WHERE id='YY20261129003'")
  proxy=createPreviewServer({apiPort,instanceId:name,isolated:true});await new Promise((done,reject)=>{proxy.once('error',reject);proxy.listen({port:frontPort,host:'127.0.0.1',backlog:2048},done)})
  return{url:`http://127.0.0.1:${frontPort}/`,apiPort,database:name,proxy,fixture,close}
 }catch(error){await close();throw error}
}
