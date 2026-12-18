import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearAuth, getToken } from './auth'

const service = axios.create({
  baseURL: '/api',
  timeout: 20000
})

/** 同一条错误 1.5 秒内只提示一次，避免并发请求刷屏 */
const recentTips = new Map()

function toast(message, type = 'error') {
  const now = Date.now()
  const last = recentTips.get(message) || 0
  if (now - last < 1500) return
  recentTips.set(message, now)
  if (recentTips.size > 30) recentTips.clear()
  ElMessage({ message, type, duration: 2600, showClose: true, grouping: true })
}

let redirecting = false

/** 把 HTTP / 网络异常翻译成用户能看懂的话 */
function friendlyMessage(error) {
  const status = error.response?.status
  const serverMessage = error.response?.data?.message
  if (serverMessage) return serverMessage
  if (error.code === 'ECONNABORTED' || /timeout/i.test(error.message || '')) {
    return '请求超时，请检查网络后重试'
  }
  if (error.message === 'Network Error') {
    return '无法连接服务器，请确认后端服务是否已启动'
  }
  const map = {
    400: '请求参数有误，请检查填写内容',
    401: '登录状态已失效，请重新登录',
    403: '没有操作权限，请联系管理员',
    404: '请求的资源不存在',
    405: '接口不允许该操作',
    413: '文件过大，请压缩后再上传',
    429: '操作太频繁，请稍后再试',
    500: '服务器开小差了，请稍后重试',
    502: '服务暂时不可用，请稍后重试',
    503: '服务正在重启，请稍后再试'
  }
  if (map[status]) return map[status]
  if (status) return `请求失败（${status}）`
  return '网络异常，请稍后重试'
}

service.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    const res = response.data
    // 静默请求（如后台轮询）不弹全局提示，由调用方自行处理
    const silent = response.config?.silent
    if (res && typeof res === 'object' && 'code' in res && res.code !== 200) {
      if (!silent) toast(res.message || '操作失败')
      const error = new Error(res.message || '操作失败')
      error.code = res.code
      error.friendlyMessage = res.message || '操作失败'
      error.handled = true
      return Promise.reject(error)
    }
    return res
  },
  (error) => {
    // 主动取消的请求（如快速切页、重复点击）不需要任何提示
    if (axios.isCancel(error) || error.code === 'ERR_CANCELED') {
      error.handled = true
      return Promise.reject(error)
    }

    const status = error.response?.status
    const silent = error.config?.silent

    if (status === 401) {
      if (!redirecting) {
        redirecting = true
        if (!silent) toast('登录已过期，请重新登录')
        clearAuth()
        // 带上完整地址（含查询参数），登录后回到原页面
        const current = window.location.pathname + window.location.search
        setTimeout(() => {
          window.location.href = current.startsWith('/login')
            ? '/login'
            : `/login?redirect=${encodeURIComponent(current)}`
          redirecting = false
        }, 600)
      }
      error.handled = true
      error.friendlyMessage = '登录状态已失效，请重新登录'
      return Promise.reject(error)
    }

    const message = friendlyMessage(error)
    if (!silent && status !== 401) toast(message)
    // 标记已全局提示，页面只需处理状态，不必重复弹窗
    error.handled = true
    error.friendlyMessage = message
    return Promise.reject(error)
  }
)

export default service
