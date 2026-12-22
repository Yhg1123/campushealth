<script setup>
// 【前端】【智能候诊】在候诊回复生成时展示等待进度与已收到的文字。
import { ref, watch } from 'vue'
import { api } from '../api.mjs'
import { refreshWorkspace } from '../store'
import AiReplyText from './AiReplyText.vue'

const props = defineProps({ conversation: Object })
const emit = defineEmits(['content'])
const progress = ref(null)
const disconnected = ref(false)
const terminalStages = new Set(['done', 'failed', 'skipped', 'idle', 'handed_off'])

// 同一条消息只保留一个轮询。切换会话或发送新消息后，忽略上一次请求的结果。
watch([() => props.conversation.id, () => props.conversation.messages?.at(-1)?.id], ([id, source], _, onCleanup) => {
  let timer
  let cancelled = false
  let synced = false
  progress.value = { stage: 'queued', text: '' }
  disconnected.value = false
  onCleanup(() => {
    cancelled = true
    clearTimeout(timer)
  })

  async function poll() {
    if (document.visibilityState === 'hidden') {
      timer = setTimeout(poll, 3000)
      return
    }
    try {
      const value = await api(`/ai/consultations/${id}/progress`, { timeout: 10000 })
      if (cancelled) return
      disconnected.value = false
      if (value.sourceMessageId !== source || value.latestMessageId > source || terminalStages.has(value.stage)) {
        // 完成时保留已显示的文字，直到正式消息替换它。
        if (value.stage !== 'done') progress.value = null
        if (!synced || value.latestMessageId > source) {
          await refreshWorkspace()
          synced = true
        }
      } else {
        synced = false
        progress.value = value
        emit('content')
      }
    } catch (error) {
      if (cancelled) return
      if (error.status === 401 || error.status === 403) {
        progress.value = null
        return
      }
      disconnected.value = true
    }
    if (!cancelled) timer = setTimeout(poll, disconnected.value ? 3000 : 900)
  }
  poll()
}, { immediate: true })
</script>

<template>
  <div v-if="progress || disconnected" class="assistant-progress">
    <div v-if="!progress?.text || disconnected" class="ai-waiting" role="status">
      <span class="ai-spinner" aria-hidden="true"></span>
      {{ disconnected ? '正在重连…' : '思考中…' }}
    </div>
    <AiReplyText v-if="progress?.text" class="bubble ai-progress-preview" :text="progress.text">
      <span v-if="progress.stage==='generating' && !disconnected" class="ai-writing-cursor" aria-hidden="true"></span>
    </AiReplyText>
  </div>
</template>

<style scoped>
.assistant-progress { max-width: 92%; margin: 0 0 20px 37px; }
.ai-waiting { display: flex; align-items: center; gap: 8px; font-size: 13px; line-height: 24px; color: #695b99; }
.ai-spinner {
  width: 15px;
  height: 15px;
  border: 2px solid #ded9f3;
  border-top-color: #7661bb;
  border-radius: 50%;
  animation: ai-spin .8s linear infinite;
}
.ai-progress-preview { width: fit-content; margin: 0; background: #faf8ff; border-color: #e5dff5; color: #645e7f; }
.ai-writing-cursor { display: inline-block; width: 3px; height: 1em; margin-left: 4px; border-radius: 2px; background: #9a84cf; vertical-align: middle; animation: ai-cursor 1s ease-in-out infinite; }
@keyframes ai-spin { to { transform: rotate(360deg); } }
@keyframes ai-cursor { 50% { opacity: .2; } }
@media (max-width: 760px) {
  .assistant-progress { margin: 0 0 16px 29px; }
}
@media (prefers-reduced-motion: reduce) {
  .ai-spinner, .ai-writing-cursor { animation: none; }
}
</style>
