// 【前端】【本机开发】提供本机静态预览和 API 代理，隔离测试由 test-environment.mjs 创建实例。
import http from 'node:http'
import { readFile, stat, realpath } from 'node:fs/promises'
import { resolve, extname, sep, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createHash } from 'node:crypto'
import { readFileSync } from 'node:fs'

export const projectRoot = fileURLToPath(new URL('../../', import.meta.url))
export const projectId = createHash('sha256').update(resolve(projectRoot).toLowerCase()).digest('hex').slice(0, 20)
export const serviceName = 'campus-health-preview'
const serverHash=createHash('sha256')
for(const path of [fileURLToPath(import.meta.url),join(projectRoot,'scripts','database-health.mjs'),join(projectRoot,'scripts','database.mjs')])serverHash.update(readFileSync(path))
export const serverVersion=serverHash.digest('hex').slice(0,16)
const defaultRoot = fileURLToPath(new URL('../dist/', import.meta.url))
const types = { '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.webp': 'image/webp', '.ico': 'image/x-icon', '.json': 'application/json', '.woff2': 'font/woff2' }

export function createPreviewServer({ root = defaultRoot, instanceId = process.env.CAMPUS_HEALTH_INSTANCE || '', apiPort = Number(process.env.CAMPUS_API_PORT || 0), isolated = false } = {}) {
  const startedAt = new Date().toISOString()
  const apiAgent=apiPort?new http.Agent({keepAlive:true,maxSockets:256,maxTotalSockets:256,maxFreeSockets:64}):undefined
  const server=http.createServer(async (req, res) => {
    res.setHeader('Cache-Control', 'no-store')
    res.setHeader('X-Content-Type-Options', 'nosniff')
    if (apiPort && (req.url === '/api' || req.url.startsWith('/api/'))) {
      const proxy = http.request({hostname:'127.0.0.1',port:apiPort,agent:apiAgent,path:req.url,method:req.method,headers:req.headers,timeout:65000}, upstream => {const headers={...upstream.headers};for(const key of ['connection','keep-alive','proxy-authenticate','proxy-authorization','te','trailer','transfer-encoding','upgrade'])delete headers[key];res.writeHead(upstream.statusCode,headers);upstream.on('error',()=>res.destroy());upstream.pipe(res)})
      proxy.on('timeout',()=>proxy.destroy())
      proxy.on('error',()=>{if(!res.headersSent)res.writeHead(502,{'Content-Type':'application/json; charset=utf-8'});res.end(JSON.stringify({code:502,message:'后端服务尚未就绪，请检查一键启动窗口和服务日志。'}))})
      req.on('aborted',()=>proxy.destroy());req.pipe(proxy);return
    }
    if (!['GET', 'HEAD'].includes(req.method)) {
      res.writeHead(405, { Allow: 'GET, HEAD' }); res.end(); return
    }
    try {
      const pathname = decodeURIComponent(new URL(req.url, 'http://127.0.0.1').pathname)
      if (pathname === '/__campus_health/status') {
        const body = JSON.stringify({ service: serviceName, projectId, instanceId, pid: process.pid, startedAt, mode: apiPort ? 'full-stack' : 'static-preview', apiPort, serverVersion, isolated })
        res.writeHead(200, { 'Content-Type': types['.json'] }); res.end(req.method === 'HEAD' ? undefined : body); return
      }
      const base = await realpath(root)
      let file = resolve(base, '.' + pathname)
      const withinRoot = path => path === base || path.startsWith(base + sep)
      if (!withinRoot(file)) { res.writeHead(403); res.end(); return }
      try {
        if ((await stat(file)).isDirectory()) file = resolve(file, 'index.html')
      } catch (error) {
        if (error.code !== 'ENOENT') throw error
        if (!extname(file)) file = resolve(base, 'index.html')
      }
      file = await realpath(file)
      if (!withinRoot(file)) { res.writeHead(403); res.end(); return }
      const body = await readFile(file)
      res.writeHead(200, { 'Content-Type': types[extname(file)] || 'application/octet-stream', 'Content-Length': body.length })
      res.end(req.method === 'HEAD' ? undefined : body)
    } catch (error) {
      const code = error instanceof URIError ? 400 : ['ENOENT', 'ENOTDIR'].includes(error.code) ? 404 : 500
      res.writeHead(code, { 'Content-Type': 'text/plain; charset=utf-8' }); res.end(req.method === 'HEAD' ? undefined : code === 404 ? '页面不存在' : code === 400 ? '请求路径无效' : '本地预览服务暂时不可用')
    }
  })
  server.on('close',()=>apiAgent?.destroy())
  server.keepAliveTimeout=120000
  server.headersTimeout=130000
  server.maxConnections=2000
  return server
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const port = Number(process.env.PORT || 5173)
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    console.error('PORT 必须是 1 到 65535 之间的整数。'); process.exitCode = 1
  } else {
    const server=createPreviewServer().listen({port,host:'127.0.0.1',backlog:2048}, async () => {
      console.log(`Campus Health ready: http://127.0.0.1:${port}/`)
      if(Number(process.env.CAMPUS_API_PORT)>0){
        const [{monitorDatabase},{ensureDatabase}]=await Promise.all([import('../../scripts/database-health.mjs'),import('../../scripts/database.mjs')])
        monitorDatabase(server,{runtime:join(projectRoot,'.runtime'),recover:ensureDatabase})
      }
    })
      .on('error', error => { console.error(error.code === 'EADDRINUSE' ? `端口 ${port} 已被使用。请使用根目录一键启动脚本自动选择端口。` : error.message); process.exitCode = 1 })
  }
}
