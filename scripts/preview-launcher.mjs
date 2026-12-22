// 【前端】【本机开发】启动本机前端预览并管理端口与进程。
import { open, readFile, writeFile, mkdir, unlink, readdir, stat } from 'node:fs/promises'
import { existsSync, openSync, closeSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { spawn } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import net from 'node:net'
import { projectId, serviceName } from '../frontend/scripts/serve.mjs'

const root = fileURLToPath(new URL('../', import.meta.url))
const runtime = join(root, '.runtime')
const recordPath = join(runtime, 'service.json')
const serverPath = join(root, 'frontend', 'scripts', 'serve.mjs')
const frontend = join(root, 'frontend')
const action = process.argv[2] || 'start'
const noOpen = process.argv.includes('--no-open')
const delay = ms => new Promise(done => setTimeout(done, ms))
const alive = pid => { if (!Number.isInteger(pid) || pid <= 0) return false; try { process.kill(pid, 0); return true } catch { return false } }
const readRecord = async () => { try { return JSON.parse(await readFile(recordPath, 'utf8')) } catch { return null } }

async function inspect(port) {
  try {
    const response = await fetch(`http://127.0.0.1:${port}/__campus_health/status`, { signal: AbortSignal.timeout(900), redirect: 'error' })
    if (!response.ok) return null
    const info = await response.json()
    return info.service === serviceName && info.projectId === projectId && !info.isolated ? info : null
  } catch { return null }
}

function openBrowser(url) {
  if (noOpen) return
  const child = process.platform === 'win32'
    ? spawn('rundll32.exe', ['url.dll,FileProtocolHandler', url], { detached: true, stdio: 'ignore', windowsHide: true })
    : spawn(process.platform === 'darwin' ? 'open' : 'xdg-open', [url], { detached: true, stdio: 'ignore' })
  child.on('error', () => console.log(`请手动打开浏览器：${url}`)); child.unref()
}

async function acquireLock() {
  const path = join(runtime, 'launcher.lock')
  for (let i = 0; i < 80; i++) {
    try {
      const handle = await open(path, 'wx')
      await handle.writeFile(JSON.stringify({ pid: process.pid, createdAt: Date.now() })); await handle.close()
      return async () => { await unlink(path).catch(() => {}) }
    } catch (error) {
      if (error.code !== 'EEXIST') throw error
      try {
        const lock = JSON.parse(await readFile(path, 'utf8'))
        if (Number.isInteger(lock.pid) && !alive(lock.pid)) { await unlink(path); continue }
      } catch {
        // A just-created lock may still be empty; allow its writer to finish.
        if (Date.now() - (await stat(path).catch(() => ({ mtimeMs: Date.now() }))).mtimeMs > 30_000) await unlink(path).catch(() => {})
      }
      await delay(250)
    }
  }
  throw Error('另一个启动操作仍在进行，请稍后重试。')
}

async function latestMtime(path) {
  const info = await stat(path)
  if (!info.isDirectory()) return info.mtimeMs
  const items = await readdir(path)
  return Math.max(info.mtimeMs, ...await Promise.all(items.map(name => latestMtime(join(path, name)))))
}

async function run(command, args, cwd) {
  await new Promise((done, reject) => {
    const child = spawn(command, args, { cwd, stdio: 'inherit', windowsHide: true })
    child.on('error', reject)
    child.on('exit', code => code === 0 ? done() : reject(Error(`构建命令失败（退出码 ${code}），请检查上方输出。`)))
  })
}

async function ensureBuild() {
  const index = join(frontend, 'dist', 'index.html')
  const inputs = ['src', 'index.html', 'package.json', 'vite.config.js', ...(existsSync(join(frontend, 'public')) ? ['public'] : [])].map(path => join(frontend, path))
  const latest = Math.max(...await Promise.all(inputs.map(latestMtime)))
  if (existsSync(index) && (await stat(index)).mtimeMs >= latest) return
  const vite = join(frontend, 'node_modules', 'vite', 'bin', 'vite.js')
  if (!existsSync(vite)) {
    console.log('首次构建：正在安装前端依赖，需要联网……')
    if (process.platform === 'win32') await run(process.env.ComSpec || 'cmd.exe', ['/d', '/s', '/c', 'npm.cmd install --no-audit --no-fund'], frontend)
    else await run('npm', ['install', '--no-audit', '--no-fund'], frontend)
  }
  console.log('正在构建最新前端……')
  await run(process.execPath, [vite, 'build'], frontend)
  if (!existsSync(index)) throw Error('构建完成后未找到 dist/index.html。')
}

async function portAvailable(port) {
  return new Promise(done => {
    const probe = net.createServer()
    probe.once('error', () => done(false))
    probe.listen(port, '127.0.0.1', () => probe.close(() => done(true)))
  })
}

async function saveRecord(record) { await writeFile(recordPath, JSON.stringify(record, null, 2), 'utf8') }

async function start() {
  await ensureBuild()
  const record = await readRecord()
  const ports = [...new Set([record?.port, ...Array.from({ length: 11 }, (_, i) => 5173 + i)].filter(p => Number.isInteger(p) && p > 0 && p <= 65535))]
  for (const port of ports) {
    const info = await inspect(port)
    if (info) {
      await saveRecord({ ...info, port })
      console.log(`系统已在运行：http://127.0.0.1:${port}/`); openBrowser(`http://127.0.0.1:${port}/`); return
    }
  }
  for (const port of ports) {
    if (!await portAvailable(port)) continue
    const instanceId = randomUUID()
    const out = openSync(join(runtime, 'server.log'), 'a')
    const err = openSync(join(runtime, 'server-error.log'), 'a')
    let child
    try {
      child = spawn(process.execPath, [serverPath], { cwd: frontend, detached: true, windowsHide: true, stdio: ['ignore', out, err], env: { ...process.env, PORT: String(port), CAMPUS_HEALTH_INSTANCE: instanceId } })
    } finally { closeSync(out); closeSync(err) }
    let spawnError
    child.on('error', error => { spawnError = error }); child.unref()
    for (let attempt = 0; attempt < 40; attempt++) {
      if (spawnError) throw spawnError
      const info = await inspect(port)
      if (info?.instanceId === instanceId) {
        await saveRecord({ ...info, port })
        console.log(`启动成功：http://127.0.0.1:${port}/\n服务在后台运行，关闭此窗口不会停止。\n停止服务：双击根目录“停止项目.bat”。\n初始账号：DEMO-S001 / DEMO-D001 / DEMO-A001\n初始密码：Campus@2026\n日志目录：${runtime}`)
        openBrowser(`http://127.0.0.1:${port}/`); return
      }
      if (child.exitCode !== null) break
      await delay(150)
    }
    if (child.exitCode === null && child.pid && alive(child.pid)) process.kill(child.pid)
  }
  throw Error('5173–5183 端口均不可用或服务启动失败，请检查 .runtime/server-error.log。')
}

async function stop() {
  const record = await readRecord()
  if (!record) { console.log('当前没有本脚本启动的服务。'); return }
  const info = await inspect(record.port)
  if (!info) {
    if (alive(record.pid)) throw Error('无法核实服务身份，已保留该进程。请检查日志或原启动方式。')
    await unlink(recordPath).catch(() => {}); console.log('服务已停止。'); return
  }
  if (info.instanceId !== record.instanceId || info.pid !== record.pid || !Number.isInteger(record.pid) || record.pid <= 0 || !record.instanceId) throw Error('服务身份与启动记录不一致，未停止任何进程。')
  process.kill(record.pid)
  for (let attempt = 0; attempt < 30 && alive(record.pid); attempt++) await delay(100)
  if (alive(record.pid)) throw Error('服务尚未退出，请稍后重试。')
  await unlink(recordPath).catch(() => {}); console.log('高校学生健康管理系统已停止。')
}

try {
  const [major, minor] = process.versions.node.split('.').map(Number)
  if (major < 22 || (major === 22 && minor < 12)) throw Error('请安装 Node.js 22.12 或以上版本后重试。')
  if (!['start', 'stop', 'status'].includes(action)) throw Error('用法：node scripts/launcher.mjs start|stop|status [--no-open]')
  await mkdir(runtime, { recursive: true })
  const release = await acquireLock()
  try {
    if (action === 'start') await start()
    else if (action === 'stop') await stop()
    else {
      const record = await readRecord()
      const info = record && await inspect(record.port)
      console.log(info ? `运行中：http://127.0.0.1:${record.port}/（PID ${info.pid}）` : '当前服务未运行。')
    }
  } finally { await release() }
} catch (error) { console.error(`操作失败：${error.message}`); process.exitCode = 1 }
