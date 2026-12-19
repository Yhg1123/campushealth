<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api.mjs'
import { archivePath } from '../account-security.mjs'
import { state, refreshWorkspace } from '../store'
import UiIcon from './UiIcon.vue'

const day = ref(state.serverDate)
const files = ref([])
const busy = ref(false), enabled = ref(false), note = ref(''), error = ref('')

async function load(create = false) {
  if (busy.value) return
  busy.value = true
  note.value = error.value = ''
  if (!create) files.value = []
  try {
    const path = archivePath(day.value)
    if (create) {
      const result = await api(path, {method:'POST'})
      note.value = '已归档 ' + result.count + ' 条操作记录。'
    }
    const listing = await api(path)
    enabled.value = listing.enabled
    files.value = listing.files
    if (create) await refreshWorkspace()
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

async function download(id) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const result = await fetch('/api'+archivePath(day.value, id), {credentials:'same-origin',signal:AbortSignal.timeout(20000)})
    if (!result.ok || !result.headers.get('content-type')?.startsWith('text/csv')) {
      if (result.status === 401) window.dispatchEvent(new Event('campus-auth-expired'))
      throw new Error('下载失败，请刷新归档列表后再试。')
    }
    const url = URL.createObjectURL(await result.blob())
    const link = document.createElement('a')
    link.href = url
    link.download = '操作日志-'+day.value+'-'+id.slice(0,8)+'.csv'
    link.click()
    setTimeout(() => URL.revokeObjectURL(url),1000)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
onMounted(() => load())
</script>

<template>
  <section class="panel archive" aria-label="操作日志归档" :aria-busy="busy">
    <div class="archive-heading">
      <div>
        <h2>按日归档</h2>
        <p>保存所选日期的操作记录，不受下方筛选条件影响。每次生成独立文件。</p>
      </div>
      <div class="archive-controls">
        <input v-model="day" type="date" aria-label="归档日期" :max="state.serverDate" :disabled="busy" @change="load()"/>
        <button type="button" class="btn" :disabled="busy || !day" @click="load()">刷新列表</button>
        <button type="button" class="btn btn-primary" :disabled="busy || !enabled || !day || day>state.serverDate" @click="load(true)">生成归档</button>
      </div>
    </div>
    <p v-if="error" class="form-error" role="alert">{{ error }}</p>
    <p v-if="busy || note" role="status">{{ busy ? '处理中…' : note }}</p>
    <p v-else-if="!error && !enabled">尚未配置对象存储，可使用页面上方的导出功能。</p>
    <p v-else-if="!error && !files.length">所选日期暂无归档。</p>
    <ul v-if="files.length">
      <li v-for="file in files" :key="file.id">
        <span>{{ file.time }} 生成　{{ Math.ceil(file.bytes/1024) }} KB</span>
        <button type="button" class="btn btn-small" :disabled="busy" @click="download(file.id)">
          <UiIcon name="download" :size="15"/>下载归档
        </button>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.archive{padding:20px 22px;margin-bottom:18px}
.archive-heading,.archive-controls,.archive li{display:flex;align-items:center;gap:10px;flex-wrap:wrap}
.archive-heading,.archive li{justify-content:space-between}
.archive h2{font-size:17px}
.archive p,.archive li{font-size:13px;line-height:1.7}
.archive p{margin-top:7px}
.archive p:not(.form-error),.archive li{color:#526075}
.archive-controls input{width:166px;max-width:100%}
.archive ul{list-style:none;max-height:210px;overflow:auto;padding:0;margin:14px 0 0}
.archive li{border-top:1px solid #e2e6ed;padding:10px 0}
@media(max-width:580px){.archive{padding:14px}.archive-controls{width:100%}.archive-controls input{width:100%}.archive-controls button{flex:1}}
</style>
