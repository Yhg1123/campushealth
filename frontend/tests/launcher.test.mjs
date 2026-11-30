import test from 'node:test'
import assert from 'node:assert/strict'
import { mkdtemp, mkdir, copyFile, writeFile, readFile, rm } from 'node:fs/promises'
import { join, resolve } from 'node:path'
import { tmpdir } from 'node:os'
import { fileURLToPath } from 'node:url'
import { spawn } from 'node:child_process'
import http from 'node:http'
import { once } from 'node:events'
import {createHash} from 'node:crypto'

const source=fileURLToPath(new URL('../../',import.meta.url))
function run(command,args,cwd){return new Promise((done,reject)=>{let output='';const child=spawn(command,args,{cwd,windowsHide:true,windowsVerbatimArguments:process.platform==='win32'&&command.toLowerCase().endsWith('cmd.exe')});child.stdout.on('data',data=>output+=data);child.stderr.on('data',data=>output+=data);child.on('error',reject);child.on('exit',code=>code===0?done(output):reject(Error(output)))})}

test('中文空格路径BAT、端口避让、并发重复启动与安全停止', {timeout:30000}, async t=>{
  const root=await mkdtemp(join(tmpdir(),'校园健康 启动测试-'))
  const launcher=join(root,'scripts','launcher.mjs')
  let occupied
  t.after(async()=>{
    await run(process.execPath,[launcher,'stop'],tmpdir()).catch(()=>{})
    if(occupied)await new Promise(done=>occupied.close(done))
    assert.ok(resolve(root).startsWith(resolve(tmpdir())+'\\校园健康 启动测试-')||resolve(root).startsWith(resolve(tmpdir())+'/校园健康 启动测试-'))
    await rm(root,{recursive:true,force:true})
  })
  for(const path of ['scripts','frontend/scripts','frontend/src','frontend/dist'])await mkdir(join(root,path),{recursive:true})
  await copyFile(join(source,'scripts','preview-launcher.mjs'),launcher)
  for(const file of ['database-health.mjs','database.mjs'])await copyFile(join(source,'scripts',file),join(root,'scripts',file))
  await copyFile(join(source,'frontend','scripts','serve.mjs'),join(root,'frontend','scripts','serve.mjs'))
  await copyFile(join(source,'一键启动.bat'),join(root,'一键启动.bat'))
  for(const file of ['package.json','vite.config.js','index.html'])await writeFile(join(root,'frontend',file),'fixture')
  await writeFile(join(root,'frontend/dist/index.html'),'<h1>Fixture</h1>')
  // A test preview of this project must never become the user's running app.
  const testProjectId=createHash('sha256').update(resolve(root).toLowerCase()).digest('hex').slice(0,20)
  for(let port=5173;port<=5182;port++){
    const server=http.createServer((req,res)=>res.end(req.url==='/__campus_health/status'?JSON.stringify({service:'campus-health-preview',projectId:testProjectId,isolated:true,instanceId:'isolated-test',pid:process.pid}):'unrelated-app'))
    try{server.listen(port,'127.0.0.1');await once(server,'listening');occupied=server;break}catch{server.close()}
  }
  assert.ok(occupied,'A candidate port must be available for the collision test')
  const start=()=>process.platform==='win32'
    ? run(process.env.ComSpec||'cmd.exe',['/d','/s','/c',`""${join(root,'一键启动.bat')}" --no-open"`],tmpdir())
    : run(process.execPath,[launcher,'start','--no-open'],tmpdir())
  const output=await start();assert.match(output,/启动成功/)
  const first=JSON.parse(await readFile(join(root,'.runtime/service.json'),'utf8'))
  assert.notEqual(first.port,occupied.address().port)
  assert.match(await(await fetch(`http://127.0.0.1:${first.port}`)).text(),/Fixture/)
  const duplicates=await Promise.all([start(),start()])
  duplicates.forEach(text=>assert.match(text,/已在运行/))
  assert.equal(JSON.parse(await readFile(join(root,'.runtime/service.json'),'utf8')).pid,first.pid)
  await run(process.execPath,[launcher,'stop'],tmpdir())
  assert.equal(await(await fetch(`http://127.0.0.1:${occupied.address().port}`)).text(),'unrelated-app')
  await assert.rejects(()=>fetch(`http://127.0.0.1:${first.port}`))
})
