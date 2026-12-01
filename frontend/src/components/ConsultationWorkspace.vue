<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import { currentUser, userName } from '../store'

const props = defineProps({
  conversations: { type: Array, default: () => [] },
  conversation: Object,
  mode: { type: String, default: 'student' },
  listTitle: String,
  reply: String,
  error: String,
  send: Function
})
const emit = defineEmits(['select', 'update:reply'])
const sending = ref(false), messageArea = ref(null)
const isDoctor = computed(() => props.mode === 'doctor')
const otherName = c => isDoctor.value ? userName(c.studentId) : (c.doctorId ? userName(c.doctorId) : '等待医生接诊')
const identity = computed(() => props.conversation ? otherName(props.conversation) : '')
const canReply = computed(() => props.conversation?.status === '进行中')
const self = message => message.sender === (isDoctor.value ? '医生' : '学生')
const senderName = message => self(message) ? '我' : identity.value
const initial = name => name?.slice(0, 1) || '医'
watch(() => [props.conversation?.id, props.conversation?.messages?.length], async () => {
  await nextTick()
  if (messageArea.value) messageArea.value.scrollTop = messageArea.value.scrollHeight
}, { immediate: true })
async function submit() {
  if (sending.value || !canReply.value) return
  sending.value = true
  try { await props.send?.() } finally { sending.value = false }
}
</script>

<template>
  <div class="message-layout consultation-workspace">
    <aside class="conversation-list" aria-label="问诊列表">
      <div class="conversation-list-head"><strong>{{ listTitle }}</strong><span>{{ conversations.length }} 个问诊</span></div>
      <button v-for="c in conversations" :key="c.id" class="conversation-item" :class="{active:conversation?.id===c.id}" :aria-pressed="conversation?.id===c.id" @click="emit('select',c.id)">
        <div class="conversation-person"><span class="avatar" :class="isDoctor?'':'doctor'">{{ initial(otherName(c)) }}</span><strong>{{ otherName(c) }}</strong><time>{{ c.createdAt.slice(5,10) }}</time></div>
        <h3>{{ c.subject }}</h3>
        <div class="conversation-tail"><p class="conversation-preview">{{ c.messages?.at(-1)?.content || '暂无消息' }}</p><StatusTag :value="c.status" /></div>
      </button>
      <div v-if="!conversations.length" class="empty-state"><UiIcon name="chat" :size="32"/><h3>暂无问诊</h3><p>新的问诊会显示在这里。</p></div>
    </aside>
    <div v-if="conversation" class="chat-panel">
      <header class="chat-head">
        <div class="chat-identity"><span class="avatar" :class="isDoctor?'':'doctor'">{{ initial(identity) }}</span><div><h2>{{ identity }}</h2><p>{{ conversation.id }}</p></div><StatusTag :value="conversation.status" /></div>
        <div class="heading-actions chat-actions"><slot name="actions" /></div>
      </header>
      <div class="chat-subject"><span>问诊主题</span><h3>{{ conversation.subject }}</h3></div>
      <div ref="messageArea" class="messages" aria-label="沟通记录">
        <div class="message-date"><span>{{ conversation.createdAt.slice(0,10) }}</span></div>
        <div v-for="(m,i) in conversation.messages" :key="i" class="message" :class="{self:self(m)}">
          <span class="avatar" :class="m.sender==='医生'?'doctor':''">{{ initial(self(m)?currentUser.name:identity) }}</span>
          <div class="message-content"><div class="message-meta"><strong>{{ senderName(m) }}</strong><time>{{ m.at }}</time></div><p class="bubble">{{ m.content }}</p></div>
        </div>
        <div v-if="conversation.summary" class="consultation-summary"><strong>病历摘要</strong><p>{{ conversation.summary }}</p></div>
      </div>
      <form v-if="canReply" class="chat-compose" @submit.prevent="submit">
        <label class="compose-label" :for="'reply-'+mode">{{ isDoctor?'回复学生':'补充消息' }}</label>
        <textarea :id="'reply-'+mode" :value="reply" :aria-label="isDoctor?'医生回复内容':'补充问诊消息'" :placeholder="isDoctor?'说明相关建议或下一步服务安排…':'补充相关情况，方便医生了解你的问题…'" maxlength="1000" @input="emit('update:reply',$event.target.value)" @keydown.ctrl.enter.prevent="submit"></textarea>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
        <div class="compose-footer"><span>Ctrl + Enter 发送 <i>·</i> {{ reply?.length || 0 }}/1000</span><button class="btn btn-primary" type="submit" :disabled="sending"><UiIcon name="send" :size="16"/>{{ sending?'发送中…':(isDoctor?'发送回复':'发送消息') }}</button></div>
      </form>
      <div v-else class="read-only-message"><UiIcon name="shield" :size="16"/><span>{{ conversation.status==='待接诊'?'接诊后可继续沟通，请耐心等待。':conversation.status==='已撤销'?'问诊已撤销，当前内容为只读历史记录。':'问诊已结束，当前内容为只读历史记录。' }}</span></div>
    </div>
    <div v-else class="chat-placeholder"><UiIcon name="chat" :size="44"/><h3>开始一段健康沟通</h3><p>{{ isDoctor?'选择左侧问诊，查看学生的咨询内容。':'发起问诊后，可在这里查看进展并与医生沟通。' }}</p></div>
  </div>
</template>
