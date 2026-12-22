// 【后端测试】【服务部署】核对部署目标和初始数据迁移范围，不执行实际发布。
import assert from 'node:assert/strict'
import test from 'node:test'
import {deploymentTarget,initialBusinessSql} from '../../scripts/deploy-server.mjs'

test('部署目标拒绝包含远程命令的主机或用户',()=>{
 const good={host:'123.56.236.57',user:'root',port:22,keyFile:'deploy.pem'}
 assert.equal(deploymentTarget(good).host,good.host)
 for(const value of [{...good,host:'host;id'},{...good,user:'root && id'},{...good,port:0}])assert.throws(()=>deploymentTarget(value))
})
test('首次迁移保留账号和会话表结构，排除本机登录会话内容',()=>{
 const schema='CREATE TABLE `sys_users` (id INT);\nCREATE TABLE `auth_sessions` (id INT);\n'
 const safe=initialBusinessSql(schema+"INSERT INTO `sys_users` VALUES (1);\nINSERT INTO `auth_sessions` VALUES ('private-session','csrf');\n")
 assert.match(safe,/INSERT INTO `sys_users`/);assert.match(safe,/CREATE TABLE `auth_sessions`/)
 assert.doesNotMatch(safe,/private-session|csrf/);assert.match(safe,/DELETE FROM auth_sessions/)
 assert.throws(()=>initialBusinessSql('not a database'))
})
