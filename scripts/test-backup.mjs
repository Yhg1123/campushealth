import assert from 'node:assert/strict'
import {randomBytes} from 'node:crypto'
import {mkdir,readFile,readdir,writeFile} from 'node:fs/promises'
import {join} from 'node:path'
import {root} from './build.mjs'
import {databaseQuery,dumpTestDatabase,ensureDatabase} from './database.mjs'

const suffix=randomBytes(6).toString('hex')
const source='campus_health_backup_test_'+suffix
const restored='campus_health_restore_test_'+suffix
const created=[]
const query=(schema,sql)=>databaseQuery(`USE ${schema};\n${sql}`)
const scope="SELECT student_id FROM consultations WHERE doctor_id='test-d' AND is_simulated=FALSE"

async function tableCounts(schema){
 const tables=(await query(schema,'SHOW TABLES')).split('\n').map(name=>name.trim())
 assert.ok(tables.includes('auth_sessions'))
 for(const name of tables)assert.match(name,/^[a-zA-Z0-9_]+$/)
 return query(schema,tables.sort().map(name=>`SELECT '${name}',COUNT(*) FROM \`${name}\``).join(' UNION ALL '))
}

async function verifyPlan(schema){
 const plan=await query(schema,'EXPLAIN FORMAT=TRADITIONAL '+scope)
 const columns=plan.split('\t')
 assert.equal(columns[5],'idx_consultations_doctor_scope',plan)
 assert.match(columns.at(-1),/Using index(?:;|$)/)
 assert.equal(await query(schema,scope),'test-s')
 return columns[5]
}

try{
 await ensureDatabase()
 for(const schema of [source,restored]){
  await databaseQuery(`CREATE DATABASE ${schema} CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`)
  created.push(schema)
 }
 const dir=join(root,'backend/src/main/resources/db/migration')
 const migrations=(await readdir(dir)).filter(f=>/^V\d+__.*\.sql$/.test(f)).sort((a,b)=>a.localeCompare(b,'en',{numeric:true}))
 for(const file of migrations)await query(source,await readFile(join(dir,file),'utf8'))
 await query(source,`
  INSERT INTO sys_users(id,username,password_hash,role,name,department,phone) VALUES
   ('test-d','test-d','','doctor','测试医生','',''),('test-s','test-s','','student','测试学生','','');
  INSERT INTO consultations(id,student_id,doctor_id,subject,description,status,created_at,is_simulated)
   WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<500)
   SELECT CONCAT('q',n),'test-s',IF(n<=2,'test-d',NULL),'中文恢复验证','测试内容','已结束',NOW(),n=2 FROM seq;
  INSERT INTO auth_sessions(token_hash,user_id,csrf_token,expires_at,created_at)
   VALUES (SHA2(UUID(),256),'test-s',SHA2(UUID(),256),NOW()+INTERVAL 1 HOUR,NOW());
  ANALYZE TABLE consultations`)
 const index=await verifyPlan(source)
 const before=await tableCounts(source)
 const sql=await dumpTestDatabase(source)
 assert.ok(!sql.includes('\uFFFD')&&!/sk-[a-zA-Z0-9]{20,}/.test(sql),'备份编码异常或包含疑似密钥')
 await query(restored,sql+'\n')
 assert.equal(await tableCounts(restored),before)
 assert.equal(await query(restored,"SELECT COUNT(*) FROM consultations WHERE subject='中文恢复验证'"),'500')
 assert.equal(await query(restored,'SELECT COUNT(*) FROM auth_sessions'),'1')
 await query(restored,'DELETE FROM auth_sessions; ANALYZE TABLE consultations')
 assert.equal(await query(restored,'SELECT COUNT(*) FROM auth_sessions'),'0')
 assert.equal(await query(source,'SELECT COUNT(*) FROM auth_sessions'),'1')
 assert.equal(await tableCounts(source),before)
 await verifyPlan(restored)
 const report={executedAt:new Date().toISOString(),migrations:migrations.length,tables:before.split('\n').length,index,isolated:true,utf8:true,sessionsInvalidated:true}
 await mkdir(join(root,'backend/target'),{recursive:true})
 await writeFile(join(root,'backend/target/backup-report.json'),JSON.stringify(report,null,2))
 console.log('PASS 隔离备份恢复、逐表行数、中文、会话清理与覆盖索引',report)
}finally{
 await Promise.all(created.map(schema=>databaseQuery(`DROP DATABASE ${schema}`)))
}
