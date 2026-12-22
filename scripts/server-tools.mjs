// 【服务运维】提供线上入口、数据库备份和恢复操作。
import {spawn} from 'node:child_process'
import {readFile,mkdir} from 'node:fs/promises'
import {fileURLToPath} from 'node:url'
import {join,resolve,relative} from 'node:path'
import {createInterface} from 'node:readline/promises'

const root=fileURLToPath(new URL('../',import.meta.url))
export const serverUrl=value=>{const url=new URL(value);if(!['http:','https:'].includes(url.protocol)||url.username||url.password)throw Error('服务器地址无效。');return url.origin+'/'}
export const defaultServerUrl=host=>host==='123.56.236.57'?'https://123.56.236.57:8443/':serverUrl('http://'+host)
export const backupName=value=>{if(!/^campus_health_\d{8}T\d{6}Z(?:_\d{1,5})?\.sql\.gz$/.test(value))throw Error('服务器备份文件名无效。');return value}
async function target(){try{return JSON.parse(await readFile(join(root,'.runtime','deploy-target.json'),'utf8'))}catch{return {host:'123.56.236.57'}}}
function run(file,args,{input='',capture=false}={}){return new Promise((done,reject)=>{let output='',error='';const child=spawn(file,args,{cwd:root,windowsHide:true,stdio:['pipe',capture?'pipe':'inherit',capture?'pipe':'inherit']});if(capture){child.stdout.on('data',b=>output+=b);child.stderr.on('data',b=>error+=b)}child.on('error',reject);child.on('close',code=>{if(code===0){if(error)process.stderr.write(error);done(output.trim())}else reject(Error(`${file} 执行失败（${code}）${capture?'：'+(output+'\n'+error).slice(-1000):''}`))});child.stdin.on('error',()=>{});child.stdin.end(input)})}
async function healthy(url){const response=await fetch(url+'api/health',{signal:AbortSignal.timeout(10000)});if(!response.ok)throw Error('服务器尚未就绪。');const info=await response.json();if(info.service!=='campus-health-api'||info.status!=='UP'||info.database!=='MySQL')throw Error('服务器身份或数据库状态不正确。');return info}
export async function serverTools(action){
 const config=await target(),url=serverUrl(process.env.CAMPUS_SERVER_URL||defaultServerUrl(config.host))
 if(action==='open'||action==='status'){
  await healthy(url);console.log('服务器系统已就绪：'+url+'（Spring Boot + MySQL）')
  if(action==='open'&&!process.argv.includes('--no-open')){
   const file=process.platform==='win32'?'rundll32.exe':process.platform==='darwin'?'open':'xdg-open',args=process.platform==='win32'?['url.dll,FileProtocolHandler',url]:[url]
   const child=spawn(file,args,{windowsHide:true,detached:true,stdio:'ignore'});child.on('error',()=>console.log('请在浏览器打开：'+url));child.unref()
  }
  return
 }
 if(!['backup','restore'].includes(action))throw Error('支持 open / status / backup / restore。')
 if(!/^[a-zA-Z0-9][a-zA-Z0-9.-]*$/.test(config.host)||!/^[a-z_][a-z0-9_-]*$/.test(config.user||'')||!config.keyFile)throw Error('请先配置本机 .runtime/deploy-target.json 和 SSH 密钥。')
 const options=['-i',config.keyFile,'-o','BatchMode=yes','-o','IdentitiesOnly=yes','-o','StrictHostKeyChecking=accept-new','-o','ConnectTimeout=10'],host=config.user+'@'+config.host
 const ssh=(command,capture=true)=>run('ssh',[...options,'-p',String(config.port||22),host,command],{capture})
 if(action==='backup'){
  const path=await ssh('/usr/local/sbin/campus-health-backup'),name=backupName(path.split('/').at(-1));if(path!=='/var/backups/campus-health/'+name)throw Error('服务器返回了无效的备份路径。')
  const directory=join(root,'backups','server');await mkdir(directory,{recursive:true});const destination=join(directory,name)
  await run('scp',[...options,'-P',String(config.port||22),host+':'+path,relative(root,destination)])
  const media=name.replace('.sql.gz','.media.tar.gz');await run('scp',[...options,'-P',String(config.port||22),host+':/var/backups/campus-health/'+media,relative(root,join(directory,media))]);console.log('服务器数据库与海报素材已备份并下载：'+destination);return
 }
 const list=JSON.parse(await ssh("python3 -c \"import pathlib,json; p=pathlib.Path('/var/backups/campus-health'); print(json.dumps([{'name':f.name,'bytes':f.stat().st_size} for f in sorted(p.glob('campus_health_*.sql.gz'),key=lambda f:f.stat().st_mtime,reverse=True) if f.is_file() and not f.is_symlink()]))\""))
 list.forEach((entry,index)=>console.log(`${index+1}. ${backupName(entry.name)}（${entry.bytes} 字节）`));if(!list.length)throw Error('服务器还没有可恢复的备份。')
 if(process.argv.includes('--list'))return
 let ui
 try{
  ui=createInterface({input:process.stdin,output:process.stdout});const index=Number((await ui.question('请选择要恢复的服务器备份序号（回车取消）：')).trim())-1
  if(!Number.isInteger(index)||index<0||index>=list.length){console.log('已取消恢复。');return}
  const name=backupName(list[index].name);console.log('目标服务器：'+config.host+'；备份：'+name)
  if((await ui.question('恢复将替换服务器现有业务数据，操作前会自动备份。输入 RESTORE 确认：')).trim()!=='RESTORE'){console.log('已取消恢复。');return}
  console.log(await ssh('/usr/local/sbin/campus-health-restore '+name));await healthy(url);console.log('服务器数据库恢复完成，请重新登录。')
 }finally{ui?.close()}
}
if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url))serverTools(process.argv[2]||'open').catch(e=>{console.error(e.message);process.exitCode=1})
