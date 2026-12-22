// 【后端测试】【数据备份】使用独立恢复库核对备份内容与还原结果。
import {readFile,writeFile,mkdir} from 'node:fs/promises'
import {join} from 'node:path'
import {randomBytes} from 'node:crypto'
import assert from 'node:assert/strict'
import {backupDatabase,databaseQuery} from './database.mjs'
import {root} from './build.mjs'

const schema='campus_health_restore_test_'+randomBytes(6).toString('hex');let created=false
// 【后端测试】检查入口 · 数据库查询优化与备份恢复验证
try{
 const file=await backupDatabase(),sql=await readFile(file,'utf8');assert.match(sql,/翁子衡/);assert.ok(!sql.includes('\uFFFD'),'备份中不能有UTF8替换字符');assert.ok(!/sk-[a-zA-Z0-9]{20,}/.test(sql),'数据库备份不能包含AI密钥')
 assert.match(schema,/^campus_health_restore_test_[0-9a-f]+$/);await databaseQuery(`CREATE DATABASE ${schema} CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`);created=true
 await databaseQuery(`USE ${schema};\n`+sql+'\nDELETE FROM auth_sessions;')
 const source=await databaseQuery("SELECT COUNT(*) FROM campus_health.sys_users WHERE role='student'"),restored=await databaseQuery(`SELECT COUNT(*) FROM ${schema}.sys_users WHERE role='student'`);assert.equal(restored,source);assert.equal(Number(restored),6)
 const tables=await databaseQuery(`SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${schema}'`);assert.equal(Number(tables),26)
 assert.equal(await databaseQuery(`SELECT COUNT(*) FROM ${schema}.auth_sessions`),'0')
 await mkdir(join(root,'backend','target'),{recursive:true});await writeFile(join(root,'backend','target','backup-report.json'),JSON.stringify({executedAt:new Date().toISOString(),sourcePreserved:true,restoredInIsolatedSchema:true,tables:Number(tables),students:Number(restored),utf8:true,sessionsInvalidated:true},null,2));console.log('PASS SQL完整备份、UTF8姓名、26张表隔离恢复与会话清除')
}catch(error){console.error(error.message);process.exitCode=1}
finally{if(created){assert.match(schema,/^campus_health_restore_test_[0-9a-f]+$/);await databaseQuery(`DROP DATABASE ${schema}`)}}
