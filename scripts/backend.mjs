// 【后端】【本机开发】读取本地开发配置并管理后端进程，隔离测试使用独立配置。
import {spawn} from 'node:child_process'
import {readFile,writeFile,mkdir,stat,copyFile,readdir,unlink} from 'node:fs/promises'
import {openSync,closeSync,existsSync} from 'node:fs'
import {join,resolve} from 'node:path'
import {fileURLToPath} from 'node:url'
import {randomUUID,createHash} from 'node:crypto'
import net from 'node:net'
import {root,jar,buildBackend} from './build.mjs'
import {ensureDatabase} from './database.mjs'
import {projectId} from '../frontend/scripts/serve.mjs'
const runtime=join(root,'.runtime'),recordFile=join(runtime,'backend.json')
const delay=ms=>new Promise(done=>setTimeout(done,ms))
async function record(){try{return JSON.parse(await readFile(recordFile,'utf8'))}catch{return null}}
export async function localSettings(){try{const source=await readFile(join(root,'.env.local'),'utf8'),out={};for(const line of source.split(/\r?\n/)){const match=line.match(/^([A-Z][A-Z0-9_]*)=(.*)$/);if(match)out[match[1]]=match[2].trim()}return out}catch{return {}}}
export async function apiHealth(port){try{const response=await fetch(`http://127.0.0.1:${port}/api/health`,{signal:AbortSignal.timeout(1500)});if(!response.ok)return null;const info=await response.json();return info.service==='campus-health-api'&&info.projectId===projectId?info:null}catch{return null}}
async function available(port){return new Promise(done=>{const s=net.createServer();s.on('error',()=>done(false));s.listen(port,'127.0.0.1',()=>s.close(()=>done(true)))})}
export async function ensureBackend(){
 await mkdir(runtime,{recursive:true});const database=await ensureDatabase()
 const prior=await record()
 if(prior&&!prior.runtimeJar&&await apiHealth(prior.port)){await stopBackend();await delay(600)}
 const build=await buildBackend(),jarMtime=(await stat(jar)).mtimeMs,settings=await localSettings(),settingsDigest=createHash('sha256').update(JSON.stringify(settings)).digest('hex')
 if(prior){const health=await apiHealth(prior.port);if(health&&health.instanceId===prior.instanceId&&Number(health.pid)===prior.pid){if(prior.sha256===build.sha256&&prior.settingsDigest===settingsDigest)return prior;await stopBackend();await delay(600)}}
 const runtimeJar=join(runtime,'backend-'+build.sha256.slice(0,16)+'.jar');if(!existsSync(runtimeJar))await copyFile(jar,runtimeJar)
 let port;for(let p=8080;p<=8090;p++)if(await available(p)){port=p;break}if(!port)throw Error('8080–8090 端口均被占用，无法启动后端。')
 const instanceId=randomUUID(),out=openSync(join(runtime,'backend.log'),'a'),err=openSync(join(runtime,'backend-error.log'),'a')
 let child
 try{child=spawn('java',['-Dfile.encoding=UTF-8','-Duser.timezone=Asia/Shanghai','-jar',runtimeJar],{cwd:root,windowsHide:true,detached:true,stdio:['ignore',out,err],env:{...process.env,...settings,CAMPUS_API_PORT:String(port),CAMPUS_DB_URL:`jdbc:mysql://127.0.0.1:${database.port}/${database.name}?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true`,CAMPUS_DB_USER:database.user,CAMPUS_DB_PASSWORD:database.password,CAMPUS_HEALTH_INSTANCE:instanceId,CAMPUS_PROJECT_ID:projectId}})}finally{closeSync(out);closeSync(err)}
 let spawnError;child.on('error',e=>spawnError=e);child.unref();const current={port,pid:child.pid,instanceId,jarMtime,runtimeJar,sha256:build.sha256,settingsDigest}
 await writeFile(recordFile,JSON.stringify(current,null,2))
 console.log(`正在启动 Spring Boot，API 端口 ${port}……`)
 for(let i=0;i<150;i++){if(spawnError)throw spawnError;if(child.exitCode!==null)throw Error('后端启动失败，请检查 .runtime/backend.log 和 backend-error.log。');const health=await apiHealth(port);if(health?.instanceId===instanceId){for(const name of await readdir(runtime))if(/^backend-[a-f0-9]{16}\.jar$/.test(name)&&join(runtime,name)!==runtimeJar)await unlink(join(runtime,name)).catch(()=>{});console.log(`后端已就绪：http://127.0.0.1:${port}/api/health`);return current}await delay(400)}
 throw Error('后端启动超时，请查看 .runtime/backend.log。')
}
export async function stopBackend(){const current=await record();if(!current)return;const health=await apiHealth(current.port);if(!health){try{process.kill(current.pid,0);throw Error('后端身份无法核实，未停止该进程。')}catch(error){if(error.code!=='ESRCH')throw error}return}if(health.instanceId!==current.instanceId||Number(health.pid)!==current.pid)throw Error('后端身份与启动记录不一致，未停止进程。');process.kill(current.pid);console.log('Spring Boot 后端已停止。')}
if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url)){try{if(process.argv[2]==='stop')await stopBackend();else await ensureBackend()}catch(error){console.error(error.message);process.exitCode=1}}
