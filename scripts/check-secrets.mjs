// 【提交检查】提交前检查 Git 暂存文件，阻止误提交本地运行数据和密钥。
import {execFileSync} from 'node:child_process'
import {fileURLToPath} from 'node:url'
const root=fileURLToPath(new URL('../',import.meta.url))
try{
 const files=execFileSync('git',['diff','--cached','--name-only','--diff-filter=ACMR','-z'],{cwd:root}).toString('utf8').split('\0').filter(Boolean)
 const invalid=[]
 for(const file of files){
  if(/(^|\/)(\.runtime|backups|node_modules|target)(\/|$)/.test(file)||(/(^|\/)\.env/.test(file)&&file!=='.env.example')){invalid.push(file+'：本地配置或生成数据');continue}
  const bytes=execFileSync('git',['show',':'+file],{cwd:root,maxBuffer:50*1024*1024})
  if(bytes.includes(0))continue
  const text=bytes.toString('utf8')
  if(/\bsk-[A-Za-z0-9]{20,}\b/.test(text)||/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/.test(text))invalid.push(file+'：疑似密钥')
 }
 if(invalid.length)throw Error('以下文件不能提交：\n'+invalid.join('\n'))
 console.log(`已检查 ${files.length} 个暂存文件，未发现本地密钥或数据库运行数据。`)
}catch(error){console.error(error.message);process.exitCode=1}
