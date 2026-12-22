// 【版本同步】同步项目到指定的 GitHub 远程，手动入口见同步脚本。
import {execFileSync} from 'node:child_process'
import {fileURLToPath} from 'node:url'
const cwd=fileURLToPath(new URL('../',import.meta.url)),env={...process.env,GIT_TERMINAL_PROMPT:'0'}
function git(args,capture=false){return execFileSync('git',args,{cwd,env,windowsHide:true,stdio:capture?'pipe':'inherit',encoding:capture?'utf8':undefined})}
try{
 const branch=git(['branch','--show-current'],true).trim()
 if(branch!=='main')throw Error('一键同步仅适用于 main 分支。')
 // 检查实际推送地址，防止额外的 pushurl 把代码发往其他仓库。
 const destination=git(['remote','get-url','--push','--all','origin'],true).trim()
 const allowed=[
  'https://Yhg1123@github.com/Yhg1123/campushealth.git',
  'https://github.com/Yhg1123/campushealth.git',
  'git@github.com:Yhg1123/campushealth.git'
 ]
 if(!allowed.includes(destination))throw Error('请确认 origin 的唯一推送地址为 GitHub 上的 Yhg1123/campushealth。')
 git(['add','-A'])
 execFileSync(process.execPath,[fileURLToPath(new URL('./check-secrets.mjs',import.meta.url))],{cwd,stdio:'inherit'})
 if(git(['diff','--cached','--name-only'],true).trim())git(['commit','-m',process.argv.slice(2).join(' ').trim()||'更新校园健康管理系统'])
 git(['push','--no-follow-tags','origin','refs/heads/main:refs/heads/main'])
 console.log('项目已同步至 GitHub 私有仓库 Yhg1123/campushealth。')
}catch(error){console.error('同步失败：'+error.message);process.exitCode=1}
