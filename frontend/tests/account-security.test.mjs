import { test } from 'node:test'
import assert from 'node:assert/strict'
import { archivePath, loginLock, waitSeconds } from '../src/account-security.mjs'

test('只在登录次数超限且时长有效时启动倒计时', () => {
  for (const error of [{status:401}, {status:429,retryAfter:-1}, {status:429,retryAfter:'0'}])
    assert.equal(loginLock('student',error),null)
})

test('同一账号忽略大小写，切换账号不受原倒计时影响', () => {
  const lock = loginLock(' User1 ',{status:429,retryAfter:14},1000)
  assert.equal(waitSeconds(lock,'USER1',1000),14)
  assert.equal(waitSeconds(lock,'User2',1000),0)
})

test('倒计时按截止时间计算，页面恢复时不会延长等待', () => {
  const lock = loginLock('a',{status:429,retryAfter:5},1000)
  assert.equal(waitSeconds(lock,'a',5999),1)
  assert.equal(waitSeconds(lock,'a',6000),0)
  assert.equal(waitSeconds(lock,'a',9000),0)
})

test('按日期生成归档地址，下载限定为合法编号', () => {
  const date = '2026-12-20'
  const id = '12345678-1234-1234-1234-123456789abc'
  assert.equal(archivePath(date),'/admin/audit-archives?date='+date)
  assert.equal(archivePath(date,id),'/admin/audit-archives/'+date+'/'+id)
  assert.throws(()=>archivePath(date,'../private'))
  assert.throws(()=>archivePath(''))
})
