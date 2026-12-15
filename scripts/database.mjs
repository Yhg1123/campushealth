import {spawn,execFileSync} from 'node:child_process'
import {mkdir,readFile,writeFile,stat} from 'node:fs/promises'
import {existsSync,openSync,closeSync} from 'node:fs'
import {join,dirname,resolve} from 'node:path'
import {fileURLToPath} from 'node:url'
import {randomBytes} from 'node:crypto'
import net from 'node:net'
import {projectId} from '../frontend/scripts/serve.mjs'

const root=fileURLToPath(new URL('../',import.meta.url)),runtime=join(root,'.runtime')
const configFile=join(runtime,'database.json')
// MySQL's Windows command-line parser cannot reliably handle CJK data paths.
const dbRoot=join(process.env.LOCALAPPDATA||runtime,'CampusHealth',projectId,'mysql'),dataDir=join(dbRoot,'data')
const delay=ms=>new Promise(done=>setTimeout(done,ms))
function executable(name){
 const suffix=process.platform==='win32'?'.exe':''
 if(process.env.MYSQL_HOME&&existsSync(join(process.env.MYSQL_HOME,'bin',name+suffix)))return join(process.env.MYSQL_HOME,'bin',name+suffix)
 try{return execFileSync(process.platform==='win32'?'where.exe':'which',[name],{encoding:'utf8',windowsHide:true}).trim().split(/\r?\n/)[0]}catch{throw Error('未找到 MySQL 8，请安装 MySQL 并将 bin 目录加入 PATH 或设置 MYSQL_HOME。')}
}
async function command(file,args,{input='',capture=true}={}){
 return new Promise((done,reject)=>{let stdout='',stderr='';const child=spawn(file,args,{windowsHide:true,stdio:['pipe',capture?'pipe':'inherit',capture?'pipe':'inherit']});child.stdout?.setEncoding('utf8');child.stderr?.setEncoding('utf8');child.stdout?.on('data',b=>stdout+=b);child.stderr?.on('data',b=>stderr+=b);child.on('error',reject);child.on('close',code=>code===0?done(stdout.trim()):reject(Error(`MySQL 操作失败（${code}）：${stderr.slice(-1000)}`)));child.stdin.end(input)})
}
async function available(port){return new Promise(done=>{const s=net.createServer();s.on('error',()=>done(false));s.listen(port,'127.0.0.1',()=>s.close(()=>done(true)))})}
export async function readDatabaseConfig(){try{return JSON.parse(await readFile(configFile,'utf8'))}catch{return null}}
async function saveConfig(c){await writeFile(configFile,JSON.stringify(c,null,2),{mode:0o600})}
async function clientFile(c){await mkdir(dbRoot,{recursive:true});const path=join(dbRoot,'mysql-root.cnf');await writeFile(path,`[client]\nhost=127.0.0.1\nport=${c.port}\nuser=root\npassword=${c.rootPassword}\nprotocol=TCP\ndefault-character-set=utf8mb4\n`,{mode:0o600});return path}
export async function databaseQuery(sql){const c=await readDatabaseConfig();if(!c)throw Error('数据库尚未初始化。');return command(executable('mysql'),[`--defaults-extra-file=${await clientFile(c)}`,'--batch','--skip-column-names','--connect-timeout=3'],{input:sql+';\n'})}
export async function ensureDatabase(){
 await mkdir(runtime,{recursive:true})
 const mysqld=executable('mysqld'),mysql=executable('mysql')
 let c=await readDatabaseConfig()
 if(c){try{const dir=await databaseQuery('SELECT @@datadir');if(resolve(dir).toLowerCase()!==resolve(dataDir).toLowerCase())throw Error('数据库实例路径不匹配。');return c}catch(error){if(!await available(c.port))throw Error('项目数据库端口已被其他程序占用，未修改已有服务。')}}
 if(!c){
  let port
  for(let p=3307;p<=3317;p++)if(await available(p)){port=p;break}
  if(!port)throw Error('3307–3317 端口均被占用，无法启动项目数据库。')
  c={host:'127.0.0.1',port,name:'campus_health',user:'campus_health',password:randomBytes(24).toString('hex'),rootPassword:randomBytes(24).toString('hex'),initialized:false}
  await saveConfig(c)
 }
 await mkdir(dataDir,{recursive:true})
 if(!existsSync(join(dataDir,'mysql'))){
  console.log('正在初始化本项目专用的 MySQL 数据目录……')
  await command(mysqld,['--no-defaults','--initialize-insecure',`--basedir=${dirname(dirname(mysqld))}`,`--datadir=${dataDir}`,'--console'])
 }
 const out=openSync(join(runtime,'mysql.log'),'a'),err=openSync(join(runtime,'mysql-error.log'),'a')
 let child
 try{child=spawn(mysqld,['--no-defaults',`--basedir=${dirname(dirname(mysqld))}`,`--datadir=${dataDir}`,`--port=${c.port}`,'--bind-address=127.0.0.1','--mysqlx=OFF','--skip-log-bin','--character-set-server=utf8mb4','--collation-server=utf8mb4_unicode_ci',`--log-error=${join(dbRoot,'mysql-error.log')}`],{cwd:runtime,detached:true,windowsHide:true,stdio:['ignore',out,err]})}finally{closeSync(out);closeSync(err)}
 let spawnError;child.on('error',e=>spawnError=e);child.unref();c.pid=child.pid;await saveConfig(c)
 for(let attempt=0;attempt<120;attempt++){
  if(spawnError)throw spawnError
  if(child.exitCode!==null)throw Error('MySQL 启动失败，请检查 '+join(dbRoot,'mysql-error.log')+' 和 .runtime/mysql-error.log。')
  try{
   if(!c.initialized){
    // Credentials are passed over stdin and stored only in ignored local config.
    await command(mysql,['--protocol=TCP','--host=127.0.0.1',`--port=${c.port}`,'--user=root','--connect-timeout=2','--default-character-set=utf8mb4'],{input:`CREATE DATABASE IF NOT EXISTS campus_health CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;\nCREATE USER IF NOT EXISTS 'campus_health'@'127.0.0.1' IDENTIFIED BY '${c.password}';\nGRANT ALL PRIVILEGES ON campus_health.* TO 'campus_health'@'127.0.0.1';\nALTER USER 'root'@'localhost' IDENTIFIED BY '${c.rootPassword}';\n`})
    c.initialized=true;await saveConfig(c)
   }
   await databaseQuery('SELECT 1');console.log(`MySQL 已就绪：127.0.0.1:${c.port} / campus_health`);return c
  }catch{await delay(300)}
 }
 throw Error('数据库未在预期时间内就绪，请查看 '+join(dbRoot,'mysql-error.log')+'。')
}
export async function stopDatabase(){const c=await readDatabaseConfig();if(!c)return;try{const dir=await databaseQuery('SELECT @@datadir');if(resolve(dir).toLowerCase()!==resolve(dataDir).toLowerCase())throw Error('数据库实例身份不匹配。');await command(executable('mysqladmin'),[`--defaults-extra-file=${await clientFile(c)}`,'shutdown']);console.log('项目数据库已停止。')}catch(error){if(!await available(c.port))throw error}}
async function dumpSchema(c,schema){
 return command(executable('mysqldump'),[`--defaults-extra-file=${await clientFile(c)}`,'--single-transaction','--routines','--triggers','--set-gtid-purged=OFF',schema])
}

export async function dumpTestDatabase(schema){
 if(!/^campus_health_backup_test_[0-9a-f]{12}$/.test(schema))throw Error('Expected an isolated backup test database')
 return dumpSchema(await readDatabaseConfig(),schema)
}

export async function backupDatabase(){const c=await ensureDatabase();const folder=join(root,'backups');await mkdir(folder,{recursive:true});const file=join(folder,`campus_health_${new Date().toISOString().replace(/[:.]/g,'-')}.sql`);const sql=await dumpSchema(c,c.name);await writeFile(file,sql+'\n',{mode:0o600});return file}

if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url)){
 try{const action=process.argv[2]||'start';if(action==='start')await ensureDatabase();else if(action==='stop')await stopDatabase();else if(action==='backup')console.log(await backupDatabase());else throw Error('未知数据库操作。')}catch(error){console.error(error.message);process.exitCode=1}
}
