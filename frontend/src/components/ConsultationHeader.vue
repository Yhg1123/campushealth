<script setup>
// 【前端】【在线问诊】展示会话双方、接诊进度和当前问诊操作。
import {computed,ref,watch} from 'vue'
import DoctorVisitStatus from './DoctorVisitStatus.vue'
import StatusTag from './StatusTag.vue'
import UiIcon from './UiIcon.vue'
import TableAction from './TableAction.vue'
import RecordDrawer from './RecordDrawer.vue'
import {aiStatus,configureAssistant,retryAssistant,confirmAction,notify} from '../store'
const props=defineProps({conversation:Object,doctor:Boolean,identity:String,subject:String})
const busy=ref(false),briefOpen=ref(false)
watch(()=>props.conversation.id,()=>briefOpen.value=false)
const active=computed(()=>['待接诊','进行中'].includes(props.conversation.status))
const ai=computed(()=>props.conversation.assistant||{})
const lastMessage=computed(()=>props.conversation.messages?.at(-1))
const lastStudent=computed(()=>props.conversation.messages?.findLast(message=>message.sender==='学生'))
const error = computed(() => {
  if (ai.value.status !== 'failed' || lastMessage.value?.sender !== '学生' || ai.value.sourceMessageId !== lastMessage.value.id) return ''
  return (ai.value.error || '').replaceAll('DeepSeek', '深度求索').replace(/\bAI\s*/g, '智能助手')
})
const failureGuidance=computed(()=>props.doctor?'智能助手未能生成辅助回复，学生原消息已保存；医生请直接结合原始对话继续接诊。':!ai.value.enabled?'智能候诊已关闭；可重新开启并重试，或等待医生接诊。':ai.value.attempts>=3?'已达到自动重试上限；可补充新情况，或等待医生接诊。':'学生原消息已保存，可稍后重试，医生也可以直接接诊。')
// 【前端】【智能候诊】交接摘要随当前问诊同步，独立于医生主动生成的归档草稿。
const preparingBrief=computed(()=>active.value&&ai.value.enabled&&['queued','running'].includes(ai.value.status))
// 【前端】【AI 交接摘要】根据后续人工消息提示摘要时效，医生可在会话顶部预览并查看全文。
const stale=computed(()=>props.conversation.messages?.some(m=>m.sender!=='AI助手'&&m.id>props.conversation.aiBrief?.sourceMessageId))
const handoffWaiting=computed(()=>ai.value.status==='handed_off'&&ai.value.attempts>=3&&ai.value.sourceMessageId===lastStudent.value?.id)
const toggleLabel=computed(()=>ai.value.enabled?'关闭智能候诊':aiStatus.configured?'开启智能候诊':'智能候诊暂不可用')
const toggleHint=computed(()=>{
 if(!aiStatus.configured) return '智能服务暂未启用'
 if(!ai.value.enabled) return '医生不在线时，由智能助手先回应并整理信息'
 if(ai.value.doctorOnline) return '医生在线，智能助手暂停回复'
 return props.conversation.doctorId?'医生暂时离开，智能助手可先整理你的问题':'等待医生接诊，智能助手可先补充询问'
// 【前端】 【智能候诊】学生确认授权后开启候诊，关闭仅停止辅助回复。
})
async function toggle(){
 if(busy.value)return
 const conversation=props.conversation
 if(!ai.value.enabled){confirmAction('开启智能候诊','将脱敏后的本次问诊文字发送至深度求索，由智能助手自动回复并为医生整理摘要。智能回复会单独标记，不能替代医生诊疗，可随时关闭。',()=>configureAssistant(conversation,true),'同意并开启');return}
 busy.value=true;try{await configureAssistant(conversation,false)}catch(e){notify(e.message)}finally{busy.value=false}
}
async function retry(){busy.value=true;try{await retryAssistant(props.conversation);notify('已重新加入智能候诊队列。')}catch(e){notify(e.message)}finally{busy.value=false}}
</script>
<template>
 <header class="chat-head">
  <div class="chat-identity">
   <slot name="back"/>
   <span class="avatar" :class="{doctor:!doctor}">{{identity.slice(0,1) || '医'}}</span>
   <div class="chat-heading-copy">
    <div class="chat-heading-name">
     <h2>{{identity}}</h2>
     <StatusTag :value="conversation.status"/>
     <span v-if="conversation.isSimulated" class="simulation-pill" title="系统预置问诊，不代表本人健康情况。">预置记录</span>
     <DoctorVisitStatus v-else-if="!doctor&&conversation.doctorId&&active" class="chat-visit" compact :doctor-id="conversation.doctorId"/>
     <span v-else-if="doctor&&active&&ai.enabled&&!ai.doctorOnline&&!conversation.aiBrief?.text" class="chat-assistant-active">{{preparingBrief?'正在整理交接摘要':'智能候诊中'}}</span>
    </div>
    <p :title="subject">{{subject}}</p>
   </div>
  </div>
  <div class="chat-actions">
   <button v-if="!doctor&&active&&!conversation.isSimulated" type="button" class="btn assistant-switch"
       :aria-pressed="!!ai.enabled" :disabled="busy||(!aiStatus.configured&&!ai.enabled)" :title="toggleHint" @click="toggle">
    <UiIcon name="sparkles" :size="15"/>{{toggleLabel}}
   </button>
   <slot/>
  </div>
  <button v-if="doctor&&conversation.aiBrief?.text" type="button" class="assistant-brief-trigger"
      aria-label="查看智能交接摘要" aria-describedby="handoff-preview" aria-haspopup="dialog" @click="briefOpen=true">
   <span class="brief-heading">
    <UiIcon name="sparkles" :size="15"/><strong>AI 交接摘要</strong>
    <span>{{conversation.aiBrief.example?'预置记录':preparingBrief?'更新中':stale?'有后续消息':'待医生核实'}}</span>
    <span class="brief-open">查看全文<UiIcon name="chevron" :size="14"/></span>
   </span>
   <span id="handoff-preview" class="brief-preview">{{conversation.aiBrief.text}}</span>
  </button>
 </header>
 <div v-if="!doctor&&active&&ai.enabled&&handoffWaiting" class="chat-handoff-note" role="status">交接摘要已整理，请等待医生或继续补充新情况。</div>
  <div v-if="error&&active&&!conversation.isSimulated" class="assistant-error" role="alert"><strong>智能回复失败</strong><span>{{error}} {{failureGuidance}}</span><TableAction v-if="!doctor&&ai.enabled&&ai.attempts<3" :disabled="busy" @click="retry" icon="sparkles" tone="neutral">重试智能回复</TableAction></div>
  <RecordDrawer v-if="briefOpen&&doctor&&conversation.aiBrief?.text" title="智能交接摘要" :subtitle="conversation.aiBrief?.example?'系统预置记录 · 供医生核对':'深度求索 自动整理 · 尚未经医生审核'" @close="briefOpen=false"><div class="assistant-brief"><h3>接诊参考</h3><p>{{conversation.aiBrief.text}}</p><small>{{conversation.aiBrief.at}} · {{conversation.aiBrief.example?'预置摘要，未经医生核实。':stale?'有新消息，请结合完整对话核对或重新生成摘要。':'请核实学生原始信息后，再形成正式病历。'}}</small></div></RecordDrawer>
</template>
