// 【前后端】【本机开发】协调本机前后端构建和进程启停，供开发环境使用。
import {readFile,writeFile,mkdir,open,unlink} from 'node:fs/promises'
import {join,resolve} from 'node:path'
import {fileURLToPath} from 'node:url'
import {createInterface} from 'node:readline/promises'
import {root,buildFrontend,run} from './build.mjs'
import {ensureBackend,stopBackend,apiHealth} from './backend.mjs'
import {stopDatabase,backupDatabase,databaseQuery,readDatabaseConfig} from './database.mjs'
import {projectId,serverVersion} from '../frontend/scripts/serve.mjs'

const runtime=join(root,'.runtime'),action=process.argv[2]||'start'
const preview=join(root,'scripts','preview-launcher.mjs'),delay=ms=>new Promise(done=>setTimeout(done,ms))
async function withLock(fn){await mkdir(runtime,{recursive:true});const path=join(runtime,'app.lock');let acquired=false;for(let i=0;i<240;i++){try{const handle=await open(path,'wx');await handle.writeFile(String(process.pid));await handle.close();acquired=true;break}catch(error){if(error.code!=='EEXIST')throw error;try{const pid=Number(await readFile(path,'utf8'));if(pid>0){try{process.kill(pid,0)}catch{await unlink(path).catch(()=>{})}}}catch{}if(i===0)console.log('另一个启动操作正在进行，请稍候……');await delay(250)}}if(!acquired)throw Error('已有启动操作尚未完成，请查看启动窗口。');try{return await fn()}finally{await unlink(path).catch(()=>{})}}
async function currentPreview(){try{return JSON.parse(await readFile(join(runtime,'service.json'),'utf8'))}catch{return null}}
async function previewHealth(record){try{const r=await fetch(`http://127.0.0.1:${record.port}/__campus_health/status`,{signal:AbortSignal.timeout(1200)});const data=await r.json();return data.projectId===projectId&&!data.isolated?data:null}catch{return null}}
async function start(){
 await buildFrontend();const backend=await ensureBackend(),front=await currentPreview(),info=front&&await previewHealth(front)
 if(info&&(info.mode!=='full-stack'||info.apiPort!==backend.port||info.serverVersion!==serverVersion))await run(process.execPath,[preview,'stop'])
 await run(process.execPath,[preview,'start',...(process.argv.includes('--no-open')?['--no-open']:[])],{env:{...process.env,CAMPUS_API_PORT:String(backend.port)}})
}
async function stop(){await run(process.execPath,[preview,'stop']);await stopBackend();await delay(600);await stopDatabase()}
async function restore(){
 let file=process.argv[3],ui
 try{
  if(!file){ui=createInterface({input:process.stdin,output:process.stdout});file=(await ui.question('请输入 SQL 备份文件的完整路径：')).trim().replace(/^"|"$/g,'')}
  if(!file||!file.toLowerCase().endsWith('.sql'))throw Error('请选择 .sql 数据库备份文件。')
  const sql=await readFile(resolve(file),'utf8');if(!sql.includes('campus_health')||!sql.includes('sys_users'))throw Error('该文件不是本项目生成的数据库备份。')
  if(!process.argv.includes('--yes')){ui??=createInterface({input:process.stdin,output:process.stdout});if((await ui.question('恢复将替换当前数据库。系统会先自动备份。输入 RESTORE 确认：')).trim()!=='RESTORE'){console.log('已取消恢复。');return}}
  const backup=await backupDatabase();console.log('已备份恢复前的数据：'+backup)
  await run(process.execPath,[preview,'stop']);await stopBackend();await delay(600)
  const config=await readDatabaseConfig()
  try{await databaseQuery(`USE ${config.name};\n`+sql+'\nDELETE FROM auth_sessions;')}
  catch(error){console.log('恢复失败，正在还原恢复前的自动备份……');await databaseQuery(`USE ${config.name};\n`+await readFile(backup,'utf8')+'\nDELETE FROM auth_sessions;');await start();throw Error('备份文件未能成功恢复，已还原恢复前的数据。')}
  console.log('数据库恢复完成，正在重新启动服务……');await start()
 }finally{ui?.close()}
}
try{
 const[major,minor]=process.versions.node.split('.').map(Number);if(major<22||(major===22&&minor<12))throw Error('请使用 Node.js 22.12 或以上版本。')
 if(!['start','stop','status','backup','restore','build'].includes(action))throw Error('支持 start / stop / status / backup / restore / build。')
 await withLock(async()=>{if(action==='start')await start();else if(action==='stop')await stop();else if(action==='backup')console.log('完整数据库备份：'+await backupDatabase());else if(action==='restore')await restore();else if(action==='build'){await buildFrontend();const{buildBackend}=await import('./build.mjs');await buildBackend({force:true})}else{const front=await currentPreview(),info=front&&await previewHealth(front);const backend=info?.apiPort&&await apiHealth(info.apiPort);console.log(info&&backend?`项目运行中：http://127.0.0.1:${front.port}/（Spring Boot + MySQL）`:'项目尚未完整运行。')}})
}catch(error){console.error('操作失败：'+error.message);process.exitCode=1}
