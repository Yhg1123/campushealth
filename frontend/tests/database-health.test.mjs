// 【后端测试】【数据库维护】验证本机数据库启动、关闭和恢复的互斥条件。
import test from 'node:test'
import assert from 'node:assert/strict'
import {EventEmitter,once} from 'node:events'
import net from 'node:net'
import {mkdtemp,writeFile,unlink,rm} from 'node:fs/promises'
import {tmpdir} from 'node:os'
import {join,resolve,sep} from 'node:path'
import {monitorDatabase} from '../../scripts/database-health.mjs'

test('数据库恢复只处理停止的项目实例，启动锁和关闭状态阻止恢复',async t=>{
  const runtime=await mkdtemp(join(tmpdir(),'campus-db-health-'))
  const socket=net.createServer(connection=>connection.end())
  socket.listen(0,'127.0.0.1');await once(socket,'listening')
  await writeFile(join(runtime,'database.json'),JSON.stringify({port:socket.address().port}))
  let recoveries=0,release
  const server=new EventEmitter(),monitor=monitorDatabase(server,{runtime,recover:async()=>{recoveries++;await new Promise(done=>release=done)},onError:message=>assert.fail(message)})
  t.after(async()=>{monitor.stop();if(socket.listening)await new Promise(done=>socket.close(done));assert.ok(resolve(runtime).startsWith(resolve(tmpdir())+sep));await rm(runtime,{recursive:true,force:true})})
  await monitor.check();assert.equal(recoveries,0)
  await new Promise(done=>socket.close(done))
  await writeFile(join(runtime,'app.lock'),'test');await monitor.check();assert.equal(recoveries,0)
  await unlink(join(runtime,'app.lock'))
  const pending=monitor.check()
  while(!release)await new Promise(done=>setImmediate(done))
  await monitor.check();assert.equal(recoveries,1)
  release();await pending
  server.emit('close');await monitor.check();assert.equal(recoveries,1)
})
