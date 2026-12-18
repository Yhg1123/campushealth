import { createApp } from 'vue'
import ElementPlus, { ElMessage } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'
import './assets/styles.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(ElementPlus, { locale: zhCn })
app.use(router)

/**
 * 全局兜底：组件渲染或运行时异常时给出可读提示，
 * 避免出现"整页空白但没有任何反馈"的情况。
 */
let lastTipAt = 0
app.config.errorHandler = (error, instance, info) => {
  console.error('[全局异常]', info, error)
  const now = Date.now()
  if (now - lastTipAt < 2000) return
  lastTipAt = now
  ElMessage.error('页面出现异常，请刷新页面重试')
}

/** 未被业务代码捕获的 Promise 异常：request.js 已提示过的不再重复弹窗 */
window.addEventListener('unhandledrejection', (event) => {
  if (event.reason?.handled) return
  console.error('[未处理的异步异常]', event.reason)
})

app.mount('#app')
