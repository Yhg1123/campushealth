export function waitSeconds(lock, username, now = Date.now()) {
  if (!lock || lock.account !== username.trim().toLowerCase()) return 0
  return Math.max(0, Math.ceil((lock.until - now) / 1000))
}

export function loginLock(username, error, now = Date.now()) {
  if (error.status !== 429 || !Number.isSafeInteger(error.retryAfter) || error.retryAfter < 1) return null
  return {account:username.trim().toLowerCase(), until:now+error.retryAfter*1000}
}

export function archivePath(date, id) {
  const root = '/admin/audit-archives'
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error('请选择归档日期。')
  if (id === undefined) return root+'?date='+date
  if (!/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/.test(id)) throw new Error('归档编号不正确。')
  return root+'/'+date+'/'+id
}
