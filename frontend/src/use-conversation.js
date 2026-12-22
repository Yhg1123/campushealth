// 【前端】【在线问诊】管理会话选择、未发送草稿、消息发送及切换后的内容恢复。
import { computed, reactive, watch } from 'vue'
import { currentPage, navigate, notify, replacePageQuery, routeQuery, sendMessage } from './store'

// 当前账号工作台销毁时同时清空草稿，问诊文字不进入地址栏或浏览器持久存储。
export function useConversation(items, doctor = false) {
  const drafts = reactive(new Map())
  const failures = reactive(new Map())
  const sending = reactive(new Set())
  const requested = computed(() => currentPage.value === 'consultations' && routeQuery.value.consultation)
  const conversation = computed(() => requested.value
    ? items.value.find(item => item.id === requested.value)
    : items.value[0])

  // 首次进入也固定会话。刷新列表或新问诊到达时，不能把正在输入的消息切到另一人。
  watch([currentPage, conversation, requested], ([page, item, id]) => {
    if (page !== 'consultations' || !item || id) return
    replacePageQuery('consultations', { ...routeQuery.value, consultation: item.id })
  }, { immediate: true })

  function selectConversation(id) {
    if (id !== requested.value) navigate('consultations', { consultation: id })
  }
  const reply = computed({
    get: () => drafts.get(conversation.value?.id) || '',
    set(text) {
      const id = conversation.value?.id
      if (!id) return
      if (text) drafts.set(id, text)
      else drafts.delete(id)
      failures.delete(id)
    }
  })
  const chatError = computed(() => failures.get(conversation.value?.id) || '')
  const pending = computed(() => sending.has(conversation.value?.id))
  async function send() {
    const item = conversation.value
    const text = reply.value
    if (!item || pending.value) return
    const id = item.id
    if (!text.trim()) {
      failures.set(id, '请先输入消息内容。')
      return
    }
    failures.delete(id)
    sending.add(id)
    try {
      await sendMessage(item, text)
      if (drafts.get(id) === text) drafts.delete(id)
      if (requested.value === id) notify(doctor ? '回复已发送。' : '消息已发送。')
    } catch (e) {
      failures.set(id, e.message)
    } finally {
      sending.delete(id)
    }
  }
  return { conversation, selectConversation, reply, chatError, send, pending }
}
