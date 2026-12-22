// 【前后端】【项目构建】定位 Maven，分别构建后端 JAR 和前端静态资源。
import {spawn} from 'node:child_process'
import {readFile,writeFile,mkdir,readdir,stat} from 'node:fs/promises'
import {existsSync} from 'node:fs'
import {join,resolve} from 'node:path'
import {fileURLToPath} from 'node:url'
import {homedir} from 'node:os'
import {createHash} from 'node:crypto'

// 【前后端】功能模块 · 前后端项目框架与开发环境配置
export const root=fileURLToPath(new URL('../',import.meta.url))
export const jar=join(root,'backend','target','campus-health-server.jar')
const version='3.9.16'
export async function run(file,args,{cwd=root,capture=false,verbatim=false,env=process.env}={}){return new Promise((done,reject)=>{let out='';const child=spawn(file,args,{cwd,env,windowsHide:true,windowsVerbatimArguments:verbatim,stdio:capture?['ignore','pipe','pipe']:'inherit'});if(capture){child.stdout.on('data',b=>out+=b);child.stderr.on('data',b=>out+=b)}child.on('error',reject);child.on('exit',code=>code===0?done(out):reject(Error(`命令执行失败（${code}）：${out.slice(-5000)}`)))})}
async function findMaven(directory,depth=0){if(depth>5||!existsSync(directory))return null;for(const entry of await readdir(directory,{withFileTypes:true})){const file=join(directory,entry.name);if(entry.isDirectory()){const found=await findMaven(file,depth+1);if(found)return found}else if(entry.name===(process.platform==='win32'?'mvn.cmd':'mvn')&&directory.includes('apache-maven-'+version))return file}return null}
export async function maven(){
 const existing=await findMaven(join(homedir(),'.m2','wrapper','dists'))
 if(existing)return existing
 const folder=join(root,'.runtime','tools'),destination=join(folder,'apache-maven-'+version,'bin',process.platform==='win32'?'mvn.cmd':'mvn')
 if(existsSync(destination))return destination
 if(process.platform!=='win32')return 'mvn'
 await mkdir(folder,{recursive:true});console.log(`正在准备项目构建工具 Maven ${version}……`)
 const url=`https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${version}/apache-maven-${version}-bin.zip`
 const [archive,checksum]=await Promise.all([fetch(url),fetch(url+'.sha512')]);if(!archive.ok||!checksum.ok)throw Error('无法下载 Maven，请检查网络。')
 const bytes=Buffer.from(await archive.arrayBuffer()),expected=(await checksum.text()).trim().split(/\s/)[0]
 if(createHash('sha512').update(bytes).digest('hex')!==expected)throw Error('Maven 下载校验失败。')
 const zip=join(folder,'maven.zip');await writeFile(zip,bytes)
 const quote=value=>"'"+value.replaceAll("'","''")+"'"
 await run('powershell.exe',['-NoProfile','-Command',`$ErrorActionPreference='Stop'; Expand-Archive -LiteralPath ${quote(zip)} -DestinationPath ${quote(folder)} -Force`])
 return destination
}
async function newest(path){const info=await stat(path);if(!info.isDirectory())return info.mtimeMs;return Math.max(info.mtimeMs,...await Promise.all((await readdir(path)).map(name=>newest(join(path,name))))) }
export async function buildBackend({test=false,force=false}={}){
 const latest=Math.max(await newest(join(root,'backend','src')),await newest(join(root,'backend','pom.xml')))
 const stampFile=join(root,'.runtime','backend-build.json');let stamp
 try{stamp=JSON.parse(await readFile(stampFile,'utf8'))}catch{}
 if(!force&&!test&&existsSync(jar)&&stamp?.sourceMtime>=latest){const info=await stat(jar);if(stamp.jarMtime===info.mtimeMs&&stamp.size===info.size)return stamp}
 console.log('正在构建 Spring Boot 后端……');const executable=await maven(),args=['-B',...(test?[]:['-DskipTests']),'package']
 if(process.platform==='win32'){const command=`""${executable}" ${args.join(' ')}"`;await run(process.env.ComSpec||'cmd.exe',['/d','/s','/c',command],{cwd:join(root,'backend'),verbatim:true})}
 else await run(executable,args,{cwd:join(root,'backend')})
 const info=await stat(jar),sha256=createHash('sha256').update(await readFile(jar)).digest('hex');stamp={sourceMtime:latest,jarMtime:info.mtimeMs,size:info.size,sha256};await mkdir(join(root,'.runtime'),{recursive:true});await writeFile(stampFile,JSON.stringify(stamp,null,2));return stamp
}
export async function buildFrontend(){
 const folder=join(root,'frontend'),index=join(folder,'dist','index.html'),latest=Math.max(...await Promise.all(['src','package.json','vite.config.js','index.html',...(existsSync(join(folder,'public'))?['public']:[])].map(path=>newest(join(folder,path)))))
 if(existsSync(index)&&(await stat(index)).mtimeMs>=latest)return
 const vite=join(folder,'node_modules','vite','bin','vite.js')
 if(!existsSync(vite)){console.log('正在安装前端依赖……');if(process.platform==='win32')await run(process.env.ComSpec||'cmd.exe',['/d','/s','/c','npm.cmd install --no-audit --no-fund'],{cwd:folder});else await run('npm',['install'],{cwd:folder})}
 console.log('正在构建 Vue 前端……');await run(process.execPath,[vite,'build'],{cwd:folder})
}
if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url)){try{if(process.argv[2]!=='frontend')await buildBackend({test:process.argv.includes('--test'),force:process.argv.includes('--force')});if(process.argv[2]!=='backend')await buildFrontend()}catch(error){console.error(error.message);process.exitCode=1}}
