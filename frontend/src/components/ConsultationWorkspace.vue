<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import ConsultationAssistantPanel from './ConsultationAssistantPanel.vue'
import { aiStatus,currentUser, userName } from '../store'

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
const canReply = computed(() => props.conversation?.status === '进行中' || (!isDoctor.value && props.conversation?.status === '待接诊'))
const self = message => message.sender === (isDoctor.value ? '医生' : '学生')
const senderName = message => message.sender==='AI助手'?'AI候诊助手':self(message) ? '我' : identity.value
const cleanPresetText = value => String(value||'').replace(/^课程模拟回答：\s*/,'').replace(/；不代表组员实际情况。$/,'').replace(/^课程模拟情景：\s*/,'').replace(/^课程模拟 · AI候诊示例（预置内容）\s*/,'').replace(/^课程模拟交接示例（预置内容，非实时AI生成）\s*/,'').replace(/^课程模拟记录，非真实诊疗。/,'系统整理的案例记录，不作为本人健康档案。').replace(/沟通主题：课程模拟 · /g,'沟通主题：')
const displaySubject = item => item?.isSimulated ? String(item.subject||'').replace(/^课程模拟\s*·\s*/,'案例沟通 · ') : item?.subject
const displaySummary = value => cleanPresetText(value)
const displayMessage = message => cleanPresetText(message?.content)
const aiWaiting=computed(()=>!(props.conversation?.assistant?.status==='handed_off'&&props.conversation.assistant.attempts>=3&&props.conversation.assistant.sourceMessageId===props.conversation.messages?.at(-1)?.id)&&aiStatus.configured&&canReply.value&&props.conversation?.assistant?.enabled&&!props.conversation.assistant.doctorOnline&&props.conversation.messages?.at(-1)?.sender==='学生'&&!(props.conversation.assistant.status==='failed'&&props.conversation.assistant.sourceMessageId===props.conversation.messages.at(-1)?.id))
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
      <button v-for="c in conversations" :key="c.id" :data-consultation-id="c.id" class="conversation-item" :class="{active:conversation?.id===c.id}" :aria-pressed="conversation?.id===c.id" @click="emit('select',c.id)">
        <div class="conversation-person"><span class="avatar" :class="isDoctor?'':'doctor'">{{ initial(otherName(c)) }}</span><strong>{{ otherName(c) }}</strong><time>{{ c.createdAt.slice(5,10) }}</time></div>
        <h3>{{ displaySubject(c) }}</h3>
        <div class="conversation-tail"><p class="conversation-preview">{{ displayMessage(c.messages?.at(-1)) || '暂无消息' }}</p><StatusTag :value="c.status" /></div>
      </button>
      <div v-if="!conversations.length" class="empty-state"><UiIcon name="chat" :size="32"/><h3>暂无问诊</h3><p>新的问诊会显示在这里。</p></div>
    </aside>
    <div v-if="conversation" class="chat-panel">
      <header class="chat-head">
        <div class="chat-identity"><span class="avatar" :class="isDoctor?'':'doctor'">{{ initial(identity) }}</span><div><h2>{{ identity }}</h2><p>{{ conversation.id }}</p></div><StatusTag :value="conversation.status" /><span v-if="conversation.isSimulated" class="simulation-pill">案例资料</span></div>
        <div class="heading-actions chat-actions"><slot name="actions" /></div>
      </header>
      <div class="chat-subject"><span>问诊主题</span><h3>{{ displaySubject(conversation) }}</h3></div>
      <ConsultationAssistantPanel :conversation="conversation" :doctor="isDoctor"/>
      <div ref="messageArea" class="messages" aria-label="沟通记录">
        <div class="message-date"><span>{{ conversation.createdAt.slice(0,10) }}</span></div>
        <div v-for="(m,i) in conversation.messages" :key="m.id||i" class="message" :class="{self:self(m),ai:m.sender==='AI助手'}">
          <span class="avatar" :class="m.sender==='医生'?'doctor':''">{{ m.sender==='AI助手'?'AI':initial(self(m)?currentUser.name:identity) }}</span>
          <div class="message-content"><div class="message-meta"><strong>{{ senderName(m) }}</strong><time>{{ m.at }}</time></div><p class="bubble">{{ displayMessage(m) }}</p><small v-if="m.sender==='AI助手'" class="ai-message-source">{{m.model==='local-example'?'案例参考回复 · 需医生核实':(m.provider||'DeepSeek')+' · AI 自动回复，待医生核实'}}</small></div>
        </div>
        <div v-if="aiWaiting&&!isDoctor" class="assistant-typing" role="status"><UiIcon name="sparkles" :size="15"/>AI 正在整理你的问题，医生仍可随时接诊…</div>
        <div v-if="conversation.summary" class="consultation-summary"><strong>病历摘要</strong><p>{{ displaySummary(conversation.summary) }}</p></div>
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
