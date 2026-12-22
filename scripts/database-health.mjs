// 【后端】【数据库维护】判断数据库连接及实例状态，供启动器显示故障原因。
import net from 'node:net'
import {readFile, access, open, unlink} from 'node:fs/promises'
import {join} from 'node:path'

async function listening(port) {
  return new Promise(done => {
    const socket=net.connect({host:'127.0.0.1',port})
    const finish=value=>{socket.destroy();done(value)}
    socket.setTimeout(1000,()=>finish(false))
    socket.once('connect',()=>finish(true))
    socket.once('error',()=>finish(false))
  })
}

// The preview process owns this timer, so stopping the app also stops recovery.
export function monitorDatabase(server,{runtime,recover,intervalMs=10000,onError=console.error}) {
  let busy=false,closed=false
  async function check() {
    if(busy||closed)return
    busy=true
    try {
      // Start/stop/restore operations hold this lock and manage their own database.
      try{await access(join(runtime,'app.lock'));return}catch(error){if(error.code!=='ENOENT')throw error}
      const config=JSON.parse(await readFile(join(runtime,'database.json'),'utf8'))
      if(!Number.isInteger(config.port)||config.port<1||config.port>65535)return
      if(!await listening(config.port)&&!closed){
        const lock=join(runtime,'app.lock')
        let handle
        try{handle=await open(lock,'wx')}catch(error){if(error.code==='EEXIST')return;throw error}
        try{await handle.writeFile(String(process.pid));await handle.close();await recover()}
        finally{await handle.close().catch(()=>{});await unlink(lock)}
      }
    }catch(error){if(error.code!=='ENOENT')onError('数据库自动恢复未完成：'+error.message)}
    finally{busy=false}
  }
  const timer=setInterval(check,intervalMs);timer.unref()
  function stop(){closed=true;clearInterval(timer)}
  server.once('close',stop)
  return {check,stop}
}
