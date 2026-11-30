import {execFileSync} from 'node:child_process'
import {fileURLToPath} from 'node:url'
const cwd=fileURLToPath(new URL('../',import.meta.url)),env={...process.env,GIT_TERMINAL_PROMPT:'0'}
function git(args,capture=false){return execFileSync('git',args,{cwd,env,windowsHide:true,stdio:capture?'pipe':'inherit',encoding:capture?'utf8':undefined})}
try{
 const remote=git(['remote','get-url','origin'],true).trim(),branch=git(['branch','--show-current'],true).trim()
 if(remote!=='https://gitee.com/wengziheng/campushealth.git'||branch!=='main')throw Error('远程仓库或分支与本项目约定不一致，请先核对。')
 git(['add','-A']);execFileSync(process.execPath,[fileURLToPath(new URL('./check-secrets.mjs',import.meta.url))],{cwd,stdio:'inherit'})
 if(git(['diff','--cached','--name-only'],true).trim())git(['commit','-m',process.argv.slice(2).join(' ')||'chore: sync campus health project'])
 git(['push','-u','origin','main']);console.log('项目已同步至 wengziheng/campushealth。')
}catch(error){console.error('同步失败：'+error.message);process.exitCode=1}
