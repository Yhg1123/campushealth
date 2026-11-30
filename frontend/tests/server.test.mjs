import test from 'node:test'
import assert from 'node:assert/strict'
import { mkdtemp, writeFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { once } from 'node:events'
import http from 'node:http'
import { createPreviewServer, projectId } from '../scripts/serve.mjs'

test('静态服务、身份检查、错误路径与请求方法', async t => {
  const root=await mkdtemp(join(tmpdir(),'campus-health-test-'))
  await writeFile(join(root,'index.html'),'<h1>健康系统</h1>')
  await writeFile(join(root,'app.js'),'console.log("ready")')
  const server=createPreviewServer({root,instanceId:'test-instance'})
  server.listen(0,'127.0.0.1');await once(server,'listening')
  t.after(async()=>{await new Promise(done=>server.close(done));await rm(root,{recursive:true,force:true})})
  const base=`http://127.0.0.1:${server.address().port}`
  assert.match(await(await fetch(base)).text(),/健康系统/)
  assert.equal((await fetch(base+'/student/records')).status,200)
  assert.equal((await fetch(base+'/missing.js')).status,404)
  assert.equal((await fetch(base+'/%ZZ')).status,400)
  assert.equal((await fetch(base,{method:'POST'})).status,405)
  const head=await fetch(base+'/app.js',{method:'HEAD'})
  assert.equal(head.status,200);assert.equal(await head.text(),'')
  assert.match(head.headers.get('content-type'),/javascript/)
  const info=await(await fetch(base+'/__campus_health/status')).json()
  assert.equal(info.projectId,projectId);assert.equal(info.instanceId,'test-instance')
  const traversal=await new Promise((done,reject)=>http.get(base+'/..%5cpackage.json',res=>{res.resume();done(res.statusCode)}).on('error',reject))
  assert.equal(traversal,403)
})
