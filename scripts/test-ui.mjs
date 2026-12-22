// 【前端测试】【界面测试】启动隔离环境并运行 frontend/tests/e2e-server.cjs 的三端场景。
import {isolatedEnvironment} from './test-environment.mjs'
import {run,root} from './build.mjs'
import {join} from 'node:path'
// 【前端测试】测试入口 · 系统界面兼容性与交互测试
let environment
try{environment=await isolatedEnvironment();console.log('UI回归使用隔离数据库与地址：'+environment.url);await run(process.execPath,[join(root,'frontend','tests','e2e-server.cjs')],{cwd:join(root,'frontend'),env:{...process.env,CAMPUS_HEALTH_URL:environment.url}})}catch(error){console.error(error.message);process.exitCode=1}finally{await environment?.close()}
