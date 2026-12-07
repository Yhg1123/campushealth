<script setup>
import {computed,ref,watch} from 'vue'
import UiIcon from './UiIcon.vue'
import RecordDrawer from './RecordDrawer.vue'
import {aiStatus,configureAssistant,retryAssistant,confirmAction,notify} from '../store'
const props=defineProps({conversation:Object,doctor:Boolean})
const busy=ref(false),briefOpen=ref(false)
watch(()=>props.conversation.id,()=>briefOpen.value=false)
const active=computed(()=>['待接诊','进行中'].includes(props.conversation.status))
const ai=computed(()=>props.conversation.assistant||{})
const lastMessage=computed(()=>props.conversation.messages?.at(-1))
const lastStudent=computed(()=>props.conversation.messages?.findLast(message=>message.sender==='学生'))
const error=computed(()=>ai.value.status==='failed'&&lastMessage.value?.sender==='学生'&&ai.value.sourceMessageId===lastMessage.value?.id?ai.value.error:'')
const failureGuidance=computed(()=>props.doctor?'AI 未能生成辅助回复，学生原消息已保存；医生请直接结合原始对话继续接诊。':!ai.value.enabled?'AI 候诊已关闭；可重新开启并重试，或等待医生接诊。':ai.value.attempts>=3?'已达到自动重试上限；可补充新情况，或等待医生接诊。':'学生原消息已保存，可稍后重试，医生也可以直接接诊。')
const stale=computed(()=>props.conversation.messages?.some(m=>m.sender!=='AI助手'&&m.id>props.conversation.aiBrief?.sourceMessageId))
const handoffWaiting=computed(()=>ai.value.status==='handed_off'&&ai.value.attempts>=3&&ai.value.sourceMessageId===lastStudent.value?.id)
const status=computed(()=>handoffWaiting.value?'交接摘要已整理，请等待医生或继续补充新情况。':!active.value?'问诊已结束，AI 不再自动回复':!aiStatus.configured?'AI 服务暂未启用':ai.value.doctorOnline?'医生在线，由医生继续回复':props.conversation.doctorId?'医生暂时离开，AI 可先整理你的问题':'等待医生接诊，AI 可先补充询问')
async function toggle(){
 if(busy.value)return
 if(!ai.value.enabled){confirmAction('开启AI候诊','将脱敏后的本次问诊文字发送至 DeepSeek，由 AI 自动回复并为医生整理摘要。AI 回复会单独标记，不能替代医生诊疗，可随时关闭。',()=>configureAssistant(props.conversation,true),'同意并开启');return}
 busy.value=true;try{await configureAssistant(props.conversation,false)}catch(e){notify(e.message)}finally{busy.value=false}
}
async function retry(){busy.value=true;try{await retryAssistant(props.conversation);notify('已重新加入 AI 候诊队列。')}catch(e){notify(e.message)}finally{busy.value=false}}
</script>
<template>
 <section v-if="!doctor||ai.enabled||conversation.aiBrief?.text||error" class="consultation-assistant" aria-label="AI候诊设置与交接">
  <div class="assistant-status" :class="{enabled:ai.enabled,simulated:conversation.isSimulated}"><span class="assistant-mark"><UiIcon name="sparkles" :size="17"/></span><div><strong>AI 候诊助手<span>{{conversation.isSimulated?'案例资料':ai.enabled?'已开启':'未开启'}}</span></strong><p>{{conversation.isSimulated?'这条系统整理的案例资料不会调用 DeepSeek，也不作为本人健康记录。':ai.enabled?status:active?'开启后，医生不在时由 AI 先回应并整理信息。':'本次问诊未启用 AI 候诊。'}}</p></div><button v-if="!doctor&&active&&!conversation.isSimulated" class="assistant-switch" :aria-pressed="!!ai.enabled" :disabled="busy||(!aiStatus.configured&&!ai.enabled)" @click="toggle">{{ai.enabled?'关闭 AI':'开启 AI 候诊'}}</button></div>
  <p v-if="!conversation.isSimulated&&!doctor&&ai.enabled&&active" class="assistant-care-note">AI 回复尚未经医生审核。紧急不适请立即寻求急救，勿等待在线回复。</p>
  <div v-if="error&&active&&!conversation.isSimulated" class="assistant-error" role="alert"><strong>AI 调用失败</strong><span>{{error}} {{failureGuidance}}</span><button v-if="!doctor&&ai.enabled&&ai.attempts<3" class="link-button" :disabled="busy" @click="retry">重试 AI 回复</button></div>
  <button v-if="doctor&&conversation.aiBrief?.text" class="assistant-brief-trigger" @click="briefOpen=true"><UiIcon name="clipboard" :size="15"/>查看AI交接摘要<span>未审核</span><UiIcon name="chevron" :size="13"/></button>
  <RecordDrawer v-if="briefOpen&&doctor" title="AI交接摘要" :subtitle="conversation.aiBrief?.example?'系统整理的案例资料 · 供医生核对':'DeepSeek 自动整理 · 尚未经医生审核'" @close="briefOpen=false"><div class="assistant-brief"><h3>接诊参考</h3><p>{{conversation.aiBrief.text.replace(/^课程模拟交接示例（预置内容，非实时AI生成）\n?/,'')}}</p><small>{{conversation.aiBrief.at}} · {{conversation.aiBrief.example?'系统整理的案例资料，供医生核对后完善正式记录。':stale?'有新消息，请结合完整对话核对或重新生成摘要。':'请核实学生原始信息后，再形成正式病历。'}}</small></div></RecordDrawer>
 </section>
</template>
