<script setup>
// 【前端】【在线问诊】聊天主界面，协调历史检索、长消息阅读、草稿和发送。
import ConsultationClosure from './ConsultationClosure.vue'
import ExamFindings from './ExamFindings.vue'
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import AiReplyText from './AiReplyText.vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import ConsultationHeader from './ConsultationHeader.vue'
import AiReplyProgress from './AiReplyProgress.vue'
import { aiStatus, currentUser, state, userName, routeQuery, navigate } from '../store'

const props = defineProps({
  conversations: { type: Array, default: () => [] },
  conversation: Object,
  mode: { type: String, default: 'student' },
  listTitle: String,
  reply: String,
  error: String,
  pending: Boolean,
  send: Function
})
const emit = defineEmits(['select', 'update:reply'])
const messageArea = ref(null), replyInput = ref(null), search = ref('')
const nearBottom = ref(true), latestBelow = ref(false), unseen = ref(0)
const expanded = ref(false), workspace = ref(null), expandButton = ref(null)
const mobileListOpen = ref(false), mobileBack = ref(null), conversationList = ref(null)
let previousOverflow, pagePosition, changingView = false
let positionBeforeList = null
const archived = computed(() => {
  const visit = props.conversation
  return visit?.status === '已结束' && state.records.some(r =>
    r.type === '健康问诊' && r.studentId === visit.studentId && r.sourceId === visit.id)
})
const linkedReport = computed(() => {
  const visit = props.conversation
  if (!visit?.examAppointmentId) return null
  return state.records.find(record => record.studentId === visit.studentId &&
    record.type === '体检结果' && record.sourceId === visit.examAppointmentId)
})
// 【前端】【在线问诊】记录展开前的阅读位置，切换会话或关闭长消息后恢复。
function readingPosition() {
  const area = messageArea.value
  if (!area) return null
  const messages = [...area.querySelectorAll('.message')]
  const item = messages.find(el => el.offsetTop + el.offsetHeight > area.scrollTop + 8)
  const offset = item ? area.scrollTop - item.offsetTop : 0
  return { item, offset, fraction: item && offset > 0 ? offset / item.offsetHeight : 0, bottom: area.scrollHeight - area.clientHeight - area.scrollTop < 4, top: area.scrollTop }
}
function restoreReading(position) {
  const area = messageArea.value
  if (!area || !position) return
  area.scrollTop = position.bottom ? area.scrollHeight : position.item?.isConnected ? position.item.offsetTop + (position.offset > 0 ? position.item.offsetHeight * position.fraction : position.offset) : position.top
  onScroll()
}
async function toggleExpanded() {
  if (changingView) return
  changingView = true
  const position = readingPosition()
  if (!expanded.value) {
    previousOverflow = document.body.style.overflow
    pagePosition = { x: window.scrollX, y: window.scrollY }
    document.body.style.overflow = 'hidden'
    expanded.value = true
  } else {
    expanded.value = false
    document.body.style.overflow = previousOverflow
  }
  await nextTick()
  resizeInput()
  restoreReading(position)
  expandButton.value?.focus({ preventScroll: true })
  if (!expanded.value && pagePosition) window.scrollTo(pagePosition.x, pagePosition.y)
  changingView = false
}
async function showConversationList() {
  positionBeforeList = readingPosition()
  mobileListOpen.value = true
  await nextTick()
  conversationList.value?.querySelector('.conversation-item.active')?.focus({ preventScroll: true })
}
async function selectConversation(id) {
  const sameConversation = id === props.conversation?.id
  const returningFromList = mobileListOpen.value
  mobileListOpen.value = false
  emit('select', id)
  if (!returningFromList) return
  await nextTick()
  if (sameConversation) restoreReading(positionBeforeList)
  positionBeforeList = null
  mobileBack.value?.focus({ preventScroll: true })
}
function expandedKeys(event) {
  if (!expanded.value || event.defaultPrevented) return
  if (event.key === 'Escape') { event.preventDefault();event.stopPropagation();toggleExpanded();return }
  if (event.key !== 'Tab') return
  const items = [...workspace.value.querySelectorAll('button,input,textarea,select,summary,[tabindex="0"]')].filter(el => !el.disabled && el.getClientRects().length)
  const first = items[0], last = items.at(-1)
  if (event.shiftKey && (document.activeElement === first || document.activeElement === workspace.value)) { event.preventDefault();last?.focus() }
  else if (!event.shiftKey && document.activeElement === last) { event.preventDefault();first?.focus() }
}
onBeforeUnmount(() => { if (expanded.value) document.body.style.overflow = previousOverflow })
// 【前端】检查入口 · 问诊交互与健康档案优化
watch(() => routeQuery.value.queue, () => { search.value = '' })
watch(() => props.conversation?.id, id => {
  if (!id && expanded.value) {
    expanded.value = false
    document.body.style.overflow = previousOverflow
  }
  mobileListOpen.value = false
})
const isDoctor = computed(() => props.mode === 'doctor')
const otherName = c => isDoctor.value ? userName(c.studentId) : (c.doctorId || c.closureReviewerId ? userName(c.doctorId || c.closureReviewerId) : c.studentEndedAt ? '等待医生复核' : '等待医生接诊')
const identity = computed(() => props.conversation ? otherName(props.conversation) : '')
// 【前端】功能模块 · 医生接诊与在线消息交互开发
const canReply = computed(() => props.conversation?.status === '进行中' || (!isDoctor.value && props.conversation?.status === '待接诊'))
const self = message => message.sender === (isDoctor.value ? '医生' : '学生')
const senderName = message => message.sender === 'AI助手' ? '智能候诊助手' : self(message) ? '我' : identity.value
const displaySubject = item => item?.isSimulated ? '预置问诊 · '+item.subject : item?.subject
function displayMessage(message) {
  const content = message?.content || ''
  return message?.sender === 'AI助手' ? content.replace(/^AI候诊参考[，,]/, '智能候诊参考，') : content
}
// 【前端】 【在线问诊】根据联系人、标题、消息和复核内容筛选会话。
const visibleConversations = computed(() => {
  const query = search.value.trim().toLocaleLowerCase()
  return props.conversations.filter(c => !query || [otherName(c),displaySubject(c),c.closureDecision,c.closureNote,...(c.messages||[]).map(displayMessage)].join(' ').toLocaleLowerCase().includes(query))
    .slice().sort((a,b) => (b.closureReviewedAt||b.studentEndedAt||b.messages?.at(-1)?.at||b.createdAt).localeCompare(a.closureReviewedAt||a.studentEndedAt||a.messages?.at(-1)?.at||a.createdAt))
})
const aiWaiting=computed(()=>!(props.conversation?.assistant?.status==='handed_off'&&props.conversation.assistant.attempts>=3&&props.conversation.assistant.sourceMessageId===props.conversation.messages?.at(-1)?.id)&&aiStatus.configured&&canReply.value&&props.conversation?.assistant?.enabled&&!props.conversation.assistant.doctorOnline&&props.conversation.messages?.at(-1)?.sender==='学生'&&!(props.conversation.assistant.status==='failed'&&props.conversation.assistant.sourceMessageId===props.conversation.messages.at(-1)?.id))
const initial = name => name?.slice(0, 1) || '医'
function onScroll() {
  const area = messageArea.value
  if (!area) return
  nearBottom.value = area.scrollHeight-area.clientHeight-area.scrollTop < 65
  const messages = area.querySelectorAll('.message,.assistant-progress'), last = messages[messages.length-1]
  latestBelow.value = !!last && last.offsetTop > area.scrollTop+area.clientHeight-30
  if (nearBottom.value) unseen.value = 0
}
function scrollToLatest() {
  const area = messageArea.value
  if (!area) return
  const messages = area.querySelectorAll('.message,.assistant-progress'), last = messages[messages.length-1]
  // Show the beginning of a long reply, rather than opening at its final line.
  area.scrollTop = last && last.offsetHeight > area.clientHeight-40 ? last.offsetTop-16 : area.scrollHeight
  unseen.value = 0
  onScroll()
}
// 【前端】【智能候诊】处理生成中的进度内容，正式回复到达后改用消息正文。
async function progressContent(){const follow=nearBottom.value;await nextTick();if(follow&&messageArea.value)messageArea.value.scrollTop=messageArea.value.scrollHeight;onScroll()}
watch(() => [props.conversation?.id, props.conversation?.messages?.length, props.conversation?.messages?.at(-1)?.id, props.conversation?.summary, props.conversation?.studentEndedAt, props.conversation?.closureReviewedAt], async (value,old=[]) => {
  if(value.every((item,i)=>item===old[i]))return
  const switched = value[0]!==old[0], appended = (value[1]||0)>(old[1]||0)
  const follow = switched || nearBottom.value || (appended && self(props.conversation?.messages?.at(-1)||{}))
  const scrollTop = messageArea.value?.scrollTop || 0
  await nextTick()
  if(follow)scrollToLatest()
  else if(messageArea.value){messageArea.value.scrollTop=scrollTop;unseen.value+=Math.max(0,(value[1]||0)-(old[1]||0));onScroll()}
}, { immediate: true })
function resizeInput(){const input=replyInput.value;if(input){input.style.height='auto';input.style.height=Math.min(104,Math.max(44,input.scrollHeight))+'px'}}
watch(()=>props.reply,async()=>{await nextTick();resizeInput()})
async function submit() {
  if (canReply.value && !props.pending) await props.send?.()
}
</script>

<template>
  <Teleport to="body" :disabled="!expanded">
  <div ref="workspace" class="message-layout consultation-workspace" :class="{'chat-expanded':expanded,'show-conversation-list':mobileListOpen || !conversation}" :role="expanded?'dialog':undefined" :aria-modal="expanded?'true':undefined" :aria-label="expanded?'完整问诊对话':undefined" :tabindex="expanded?-1:undefined" @keydown="expandedKeys">
    <aside ref="conversationList" class="conversation-list" aria-label="问诊列表">
      <div class="conversation-list-head"><strong>{{ listTitle }}</strong><span>{{ conversations.length }} 个问诊</span></div>
      <label class="conversation-search"><UiIcon name="search" :size="15"/><input v-model="search" type="search" aria-label="搜索问诊消息" placeholder="搜索联系人、主题或消息"/></label>
      <div class="conversation-items">
      <p v-if="routeQuery.consultation&&!conversation" class="conversation-search-empty" role="status">该问诊已不可用，请从列表重新选择。</p>
      <button v-for="c in visibleConversations" :key="c.id" :data-consultation-id="c.id" class="conversation-item" :class="{active:conversation?.id===c.id}" :aria-pressed="conversation?.id===c.id" @click="selectConversation(c.id)">
        <div class="conversation-person"><span class="avatar" :class="isDoctor?'':'doctor'">{{ initial(otherName(c)) }}</span><strong>{{ otherName(c) }}</strong><time>{{ (c.messages?.at(-1)?.at||c.createdAt).slice(5,10) }}</time></div>
        <h3><span v-if="isDoctor&&c.aiBrief?.text" class="brief-marker">AI 摘要</span>{{ displaySubject(c) }}</h3>
        <div class="conversation-tail"><p class="conversation-preview">{{ displayMessage(c.messages?.at(-1)) || '暂无消息' }}</p><StatusTag :value="c.studentEndedAt?(c.closureDecision||'待复核'):c.status" /></div>
      </button>
      <div v-if="!conversations.length" class="empty-state"><UiIcon name="chat" :size="32"/><h3>暂无问诊</h3><p>新的问诊会显示在这里。</p></div>
      <div v-else-if="!visibleConversations.length" class="conversation-search-empty">未找到相关问诊<button type="button" class="link-button" @click="search=''">清除搜索</button></div>
      </div>
    </aside>
    <div class="chat-stage">
    <div v-if="conversation" class="chat-panel">
      <ConsultationHeader :conversation="conversation" :doctor="isDoctor" :identity="identity" :subject="displaySubject(conversation)">
        <template #back>
          <button v-if="!expanded" ref="mobileBack" type="button" class="chat-back" aria-label="返回问诊列表" title="返回问诊列表" @click="showConversationList"><UiIcon name="chevron" :size="18"/></button>
        </template>
        <button ref="expandButton" type="button" class="btn chat-expand-toggle" :aria-expanded="expanded" :title="expanded?'收起阅读窗口':'放大对话，连续阅读上下文'" @click="toggleExpanded"><UiIcon :name="expanded?'minimize':'maximize'" :size="15"/>{{expanded?'收起窗口':'展开阅读'}}</button>
        <slot name="actions" />
      </ConsultationHeader>
      <div v-if="expanded" class="chat-reading-tools"><span>{{conversation.messages?.length||0}} 条消息</span><div><button type="button" @click="messageArea.scrollTop=0;onScroll()">查看开头</button><button type="button" @click="scrollToLatest">跳到最新<UiIcon name="down" :size="12"/></button></div></div>
      <div class="chat-history">
      <div ref="messageArea" class="messages" aria-label="沟通记录" tabindex="0" @scroll="onScroll">
        <div class="message-date"><span>{{ conversation.createdAt.slice(0,10) }}</span></div>
        <details v-if="linkedReport" :key="conversation.id" class="linked-report" @toggle="onScroll">
          <summary>查看体检报告 · {{ linkedReport.title }}（{{ linkedReport.date }}）</summary>
          <p>{{ linkedReport.summary }}</p>
          <ExamFindings v-if="linkedReport.values" :values="linkedReport.values" compact/>
          <small v-if="linkedReport.values?.recommendConsultation">体检医生建议问诊</small>
          <button v-if="!isDoctor" type="button" class="btn btn-small" @click="navigate('records',{source:linkedReport.sourceId})">查看完整体检档案</button>
        </details>
        <div v-for="(m,i) in conversation.messages" :key="m.id||i" class="message" :class="{self:self(m),ai:m.sender==='AI助手'}">
          <span class="avatar" :class="m.sender==='医生'?'doctor':''"><UiIcon v-if="m.sender==='AI助手'" name="sparkles" :size="15"/><template v-else>{{initial(self(m)?currentUser.name:identity)}}</template></span>
          <div class="message-content"><div class="message-meta"><strong>{{ senderName(m) }}</strong><time>{{ m.at }}</time></div><AiReplyText v-if="m.sender==='AI助手'" class="bubble" :text="displayMessage(m)"/><p v-else class="bubble">{{ displayMessage(m) }}</p><small v-if="m.sender==='AI助手'" class="ai-message-source">{{m.model==='local-example'?'预置回复 · 需医生核实':'智能生成 · 待医生核实'}}</small></div>
        </div>
        <AiReplyProgress v-if="aiWaiting&&!isDoctor" :conversation="conversation" @content="progressContent"/>
        <ConsultationClosure v-if="conversation.studentEndedAt" :visit="conversation"/>
        <div v-if="conversation.summary" class="consultation-summary"><strong>病历摘要</strong><p>{{ conversation.summary }}</p></div>
      </div>
      <button v-if="unseen||latestBelow" type="button" class="chat-latest" aria-label="回到最新消息" @click="scrollToLatest"><UiIcon name="chevron" :size="14"/>{{unseen?`${unseen} 条新消息`:'回到最新消息'}}</button>
      <span class="sr-only" role="status" aria-live="polite">{{unseen?`${unseen} 条新消息，可以点击回到最新消息查看`:''}}</span>
      </div>
      <form v-if="canReply" class="chat-compose" @submit.prevent="submit">
        <label class="compose-label" :for="'reply-'+mode">{{ isDoctor?'回复学生':'补充消息' }}</label>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
        <p v-if="!isDoctor && conversation.assistant?.enabled" class="chat-urgent-note">
          <span v-if="conversation.assistant.doctorOnline">医生在线，由医生继续回复</span><span v-else>智能回复未经医生审核</span>。紧急不适请立即求助，勿等待线上回复。
        </p>
        <div class="chat-compose-row">
          <textarea ref="replyInput" :id="'reply-'+mode" :value="reply" rows="1" :aria-label="isDoctor?'医生回复内容':'补充问诊消息'" :placeholder="isDoctor?'输入回复…':'输入消息…'" maxlength="1000" @input="emit('update:reply',$event.target.value);resizeInput()" @keydown.ctrl.enter.prevent="submit"></textarea>
          <button class="btn btn-primary chat-send" type="submit" :disabled="pending" :aria-label="pending?'发送中':(isDoctor?'发送回复':'发送消息')" title="按住控制键再按回车发送"><UiIcon name="send" :size="16"/>{{ pending?'发送中':'发送' }}</button>
        </div>
        <p v-if="reply?.length>=850" class="chat-character-count">已输入 {{reply.length}} 字，最多 1000 字</p>
      </form>
      <div v-else class="read-only-message"><UiIcon name="shield" :size="16"/><span>{{ conversation.studentEndedAt?(conversation.closureDecision||'已结束 · 待医生复核'):conversation.status==='待接诊'?'接诊后可继续沟通，请耐心等待。':conversation.status==='已撤销'?'问诊已撤销，当前内容为只读历史记录。':'问诊已结束，当前内容为只读历史记录。' }}</span>
        <button v-if="archived" type="button" class="btn btn-small" @click="navigate('records',{source:conversation.id})">查看问诊档案</button>
      </div>
    </div>
    <div v-else class="chat-placeholder"><UiIcon name="chat" :size="44"/><h3>开始一段健康沟通</h3><p>{{ isDoctor?'选择左侧问诊，查看学生的咨询内容。':'发起问诊后，可在这里查看进展并与医生沟通。' }}</p></div>
    </div>
  </div>
  </Teleport>
</template>

<style scoped>
.linked-report{max-width:680px;margin:0 auto 18px;background:white;border:1px solid #cbdff8;border-radius:12px;color:#26496c;font-size:14px;line-height:1.7;overflow-wrap:anywhere}
.linked-report summary{cursor:pointer;padding:12px 16px;font-weight:600;color:#205bb0}
.linked-report p{margin:0 16px 12px;white-space:pre-wrap}
.linked-report small{display:block;margin:0 16px 12px;color:#177568}
</style>
