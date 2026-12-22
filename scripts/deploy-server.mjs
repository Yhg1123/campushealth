// 【前后端】【服务部署】构建发布包并更新远端服务，部署后核验运行结果。
import {spawn,execFileSync} from 'node:child_process'
import {readFile,writeFile,mkdir,cp,readdir,stat} from 'node:fs/promises'
import {resolve,join,relative} from 'node:path'
import {createHash} from 'node:crypto'
import {gzipSync} from 'node:zlib'
import {fileURLToPath} from 'node:url'
import {root,buildBackend,buildFrontend,jar} from './build.mjs'
import {backupDatabase} from './database.mjs'
import {defaultServerUrl} from './server-tools.mjs'
import {localSettings} from './backend.mjs'
import {projectId} from '../frontend/scripts/serve.mjs'

export function deploymentTarget(value){
 if(!value||!/^[a-zA-Z0-9][a-zA-Z0-9.-]*$/.test(value.host)||!/^[a-z_][a-z0-9_-]*$/.test(value.user)||!Number.isInteger(value.port)||value.port<1||value.port>65535||!value.keyFile)throw Error('部署目标配置不正确。')
 return{...value,keyFile:resolve(value.keyFile)}
}
export function initialBusinessSql(sql){
 // mysqldump encodes record newlines as escapes, so each INSERT is one physical line.
 const result=sql.replace(/^INSERT INTO `auth_sessions`[^\r\n]*\r?\n/gm,'')
 if(/^INSERT INTO `auth_sessions`/m.test(result))throw Error('无法安全移除本机登录会话。')
 if(!result.includes('CREATE TABLE `sys_users`')||!result.includes('CREATE TABLE `auth_sessions`'))throw Error('备份缺少账号或会话表结构。')
 return result+'\nDELETE FROM auth_sessions;\nUPDATE doctor_presence SET is_available=FALSE;\n'
}
async function command(file,args,{input='',capture=false}={}){
 return new Promise((done,reject)=>{let output='';const child=spawn(file,args,{cwd:root,windowsHide:true,stdio:['pipe',capture?'pipe':'inherit',capture?'pipe':'inherit']});if(capture){child.stdout.on('data',b=>output+=b);child.stderr.on('data',b=>output+=b)}child.on('error',reject);child.on('close',code=>code===0?done(output.trim()):reject(Error(`${file} 执行失败（${code}）${capture?'：'+output.slice(-1500):''}`)));child.stdin.on('error',()=>{});child.stdin.end(input)})
}
// 【前后端】检查入口 · 服务器部署与运行环境验证
export async function deployServer(){
 const configPath=process.env.CAMPUS_DEPLOY_CONFIG||join(root,'.runtime','deploy-target.json')
 const target=deploymentTarget(JSON.parse(await readFile(configPath,'utf8')));await stat(target.keyFile)
 const options=['-i',target.keyFile,'-o','BatchMode=yes','-o','IdentitiesOnly=yes','-o','StrictHostKeyChecking=accept-new','-o','ConnectTimeout=10','-o','ServerAliveInterval=15','-o','ServerAliveCountMax=3']
 const host=target.user+'@'+target.host
 const ssh=(args,options2={})=>command('ssh',[...options,'-p',String(target.port),host,...args],options2)
 if(process.argv.includes('--status')){console.log(await ssh(['systemctl is-active campus-health mysql nginx; curl -fsS http://127.0.0.1/api/health'],{capture:true}));return}
 await buildBackend();await buildFrontend()
 console.log('正在准备服务器运行环境……')
 await ssh(['bash','-s'],{input:await readFile(join(root,'deploy','provision.sh'),'utf8')})
 const revision=execFileSync('git',['rev-parse','--short=12','HEAD'],{cwd:root,encoding:'utf8'}).trim()
 const release=new Date().toISOString().replaceAll(':','-').replace('.','-')+'_'+revision
 const staging=join(root,'.runtime','deploy',release),payload=join(staging,'payload')
 await mkdir(join(payload,'deploy'),{recursive:true});await cp(jar,join(payload,'server.jar'));await cp(join(root,'frontend','dist'),join(payload,'www'),{recursive:true})
 for(const file of ['provision.sh','configure-env.py','campus-health.service','nginx.conf','nginx-api.conf','backup.sh','restore.sh','media-archive.py','prune-releases.py','campus-health-backup.service','campus-health-backup.timer','activate.sh'])await writeFile(join(payload,'deploy',file),(await readFile(join(root,'deploy',file),'utf8')).replaceAll('\r\n','\n'))
 await writeFile(join(payload,'release.json'),JSON.stringify({release,revision,projectId,createdAt:new Date().toISOString()}))
 const checks=[]
 async function hashes(directory){for(const item of await readdir(directory,{withFileTypes:true})){const file=join(directory,item.name);if(item.isDirectory())await hashes(file);else{const path=relative(payload,file).replaceAll('\\','/');if(/[\r\n]/.test(path))throw Error('发布文件名无效。');checks.push(createHash('sha256').update(await readFile(file)).digest('hex')+'  '+path)}}}
 await hashes(payload);await writeFile(join(payload,'SHA256SUMS'),checks.join('\n')+'\n')
 const archive=join(staging,release+'.tar.gz');await command('tar',['-czf',archive,'-C',payload,'.'])
 console.log('正在上传发布文件，密钥与本地配置不会进入发布包……')
 await command('scp',[...options,'-P',String(target.port),relative(root,archive),host+':/opt/campus-health/incoming/'+release+'.tar.gz'])
 await ssh([`install -d -m 755 /opt/campus-health/releases/${release} && tar -xzf /opt/campus-health/incoming/${release}.tar.gz -C /opt/campus-health/releases/${release} && chown -R root:root /opt/campus-health/releases/${release} && chmod -R u=rwX,go=rX /opt/campus-health/releases/${release}`])
 const settings=await localSettings(),allowed={projectId}
 for(const key of ['DEEPSEEK_API_KEY','DEEPSEEK_BASE_URL','DEEPSEEK_MODEL'])if(process.env[key]||settings[key])allowed[key]=process.env[key]||settings[key]
 await ssh(['python3',`/opt/campus-health/releases/${release}/deploy/configure-env.py`],{input:JSON.stringify(allowed)})
 if(process.argv.includes('--bootstrap-data')){
  const count=await ssh([`mysql -NBe "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='campus_health'"`],{capture:true})
  if(count!=='0')throw Error('服务器已有业务表，拒绝用本机数据库覆盖。请去掉 --bootstrap-data。')
  const backup=await backupDatabase();const sql=initialBusinessSql(await readFile(backup,'utf8')),file=join(staging,release+'.sql.gz')
  await writeFile(file,gzipSync(sql),{mode:0o600});console.log('正在迁移首次业务数据；不迁移本机登录会话。')
  await command('scp',[...options,'-P',String(target.port),relative(root,file),host+':/opt/campus-health/incoming/'+release+'.sql.gz'])
 }
 await ssh(['bash',`/opt/campus-health/releases/${release}/deploy/activate.sh`,release,...(process.argv.includes('--bootstrap-data')?['bootstrap']:[])])
 const url=defaultServerUrl(target.host)
 await writeFile(join(root,'.runtime','deployment.json'),JSON.stringify({host:target.host,release,revision,url,deployedAt:new Date().toISOString()},null,2))
 console.log(`服务器内部检查通过，公网访问地址：${url}`)
}
if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url))deployServer().catch(e=>{console.error(e.message);process.exitCode=1})
