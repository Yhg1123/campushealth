// 【后端测试】【服务运维】核对线上入口地址和恢复操作的输入要求。
import test from 'node:test'
import assert from 'node:assert/strict'
import {mkdtemp,mkdir,copyFile,readFile,rm} from 'node:fs/promises'
import {tmpdir} from 'node:os'
import {join,resolve} from 'node:path'
import {fileURLToPath} from 'node:url'
import {spawn} from 'node:child_process'
import {createServer} from 'node:http'
import {serverUrl,backupName,defaultServerUrl} from '../../scripts/server-tools.mjs'

test('校园健康默认使用独立的 HTTPS 端口，其他主机沿用原入口',()=>{
 assert.equal(defaultServerUrl('123.56.236.57'),'https://123.56.236.57:8443/')
 assert.equal(defaultServerUrl('localhost'),'http://localhost/')
})

test('线上入口校验网址，恢复只能选服务器自己的备份文件',()=>{
 assert.equal(serverUrl('http://123.56.236.57/test?x=1'),'http://123.56.236.57/')
 assert.throws(()=>serverUrl('file:///etc/passwd'));assert.throws(()=>serverUrl('https://user:secret@example.com'))
 assert.equal(backupName('campus_health_20261207T160000Z.sql.gz'),'campus_health_20261207T160000Z.sql.gz')
 for(const value of ['../../private.sql.gz','campus_health_20261207T160000Z.sql.gz;id','backup.sql'])assert.throws(()=>backupName(value))
})
test('本地BAT只打开线上系统，不创建或启动本地数据库',{timeout:20000},async()=>{
 const root=await mkdtemp(join(tmpdir(),'校园健康 云端入口-')),source=fileURLToPath(new URL('../../',import.meta.url))
 const server=createServer((req,res)=>{res.setHeader('Content-Type','application/json');res.end(JSON.stringify({service:'campus-health-api',status:'UP',database:'MySQL'}))})
 try{
  await mkdir(join(root,'scripts'));await copyFile(join(source,'scripts/server-tools.mjs'),join(root,'scripts/server-tools.mjs'));await copyFile(join(source,'一键启动.bat'),join(root,'一键启动.bat'))
  await new Promise(done=>server.listen(0,'127.0.0.1',done));const url='http://127.0.0.1:'+server.address().port+'/'
  const file=process.platform==='win32'?process.env.ComSpec||'cmd.exe':process.execPath,args=process.platform==='win32'?['/d','/s','/c',`""${join(root,'一键启动.bat')}" --no-open"`]:[join(root,'scripts/server-tools.mjs'),'open','--no-open']
  const output=await new Promise((done,reject)=>{let text='';const p=spawn(file,args,{cwd:tmpdir(),env:{...process.env,CAMPUS_SERVER_URL:url},windowsHide:true,windowsVerbatimArguments:process.platform==='win32',stdio:['ignore','pipe','pipe']});p.stdout.on('data',b=>text+=b);p.stderr.on('data',b=>text+=b);p.on('error',reject);p.on('close',code=>code===0?done(text):reject(Error(text)))})
  assert.match(output,/服务器系统已就绪/);assert.ok(output.includes(url));await assert.rejects(readFile(join(root,'.runtime/database.json')),{code:'ENOENT'})
 }finally{
  await new Promise(done=>server.close(done));assert.ok(resolve(root).startsWith(resolve(tmpdir())+ (process.platform==='win32'?'\\':'/')+'校园健康 云端入口-'));await rm(root,{recursive:true,force:true})
 }
})
