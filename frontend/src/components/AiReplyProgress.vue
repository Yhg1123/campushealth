<script setup>
import {computed,onBeforeUnmount,ref,watch} from 'vue'
import {api} from '../api.mjs'
import {refreshWorkspace} from '../store'
import AiReplyText from './AiReplyText.vue'
import UiIcon from './UiIcon.vue'
const props=defineProps({conversation:Object})
const emit=defineEmits(['content'])
const progress=ref({stage:'queued',text:''}),elapsed=ref(0),disconnected=ref(false)
const stages=['preparing','connecting','generating','saving']
const labels=['整理问题','连接服务','生成回复','保存结果']
const stageIndex=computed(()=>stages.indexOf(progress.value.stage))
const title=computed(()=>disconnected.value?'正在重新获取进度':({queued:'请求已提交，正在排队',preparing:'正在整理本次问题',connecting:'正在连接智能服务',generating:progress.value.text?'智能助手正在逐步回复':'智能服务已连接，正在生成回复',saving:'回复已生成，正在保存',done:'回复已完成',handed_off:'医生已接管本次沟通',idle:'正在同步问诊状态',failed:'本次生成未完成，原消息已保留',skipped:'本次生成已停止'})[progress.value.stage]||'正在处理你的问题')
let epoch=0,pollTimer,clockTimer,started=0,elapsedOffset=0,finished=false
async function poll(generation,id,source){
 if(generation!==epoch)return
 if(document.visibilityState==='hidden'){pollTimer=setTimeout(()=>poll(generation,id,source),3000);return}
 try{
  const value=await api(`/ai/consultations/${id}/progress`,{timeout:10000})
  if(generation!==epoch)return
  disconnected.value=false
  if(value.sourceMessageId!==source||value.latestMessageId>source){await refreshWorkspace();if(generation!==epoch)return}
  if(value.sourceMessageId===source){
   progress.value=value;emit('content');elapsed.value=Math.max(elapsed.value,value.elapsedSeconds||0);elapsedOffset=Math.max(elapsedOffset,(value.elapsedSeconds||0)-Math.floor((performance.now()-started)/1000))
   if(['done','failed','skipped','idle','handed_off'].includes(value.stage)&&!finished){finished=true;await refreshWorkspace()}
  }
 }catch(error){if(generation!==epoch)return;if(error.status===401||error.status===403){progress.value={stage:'idle',text:''};return}disconnected.value=true}
 if(generation===epoch)pollTimer=setTimeout(()=>poll(generation,id,source),disconnected.value?3000:900)
}
watch(()=>[props.conversation.id,props.conversation.messages?.at(-1)?.id],([id,source])=>{
 epoch++;clearTimeout(pollTimer);clearInterval(clockTimer);progress.value={stage:'queued',text:''};elapsed.value=0;elapsedOffset=0;disconnected.value=false;finished=false;started=performance.now()
 const generation=epoch;clockTimer=setInterval(()=>{elapsed.value=Math.max(elapsed.value,Math.floor((performance.now()-started)/1000)+elapsedOffset)},1000)
 poll(generation,id,source)
},{immediate:true})
onBeforeUnmount(()=>{epoch++;clearTimeout(pollTimer);clearInterval(clockTimer)})
</script>
<template>
 <section class="assistant-progress" aria-label="智能回复处理进度">
  <header><span class="progress-mark"><UiIcon name="sparkles" :size="18"/></span><div><strong role="status" aria-live="polite">{{title}}</strong><small>深度求索 · 处理进度</small></div><time>已等待 {{elapsed}} 秒</time></header>
  <ol class="ai-progress-steps" aria-label="回复处理阶段"><li v-for="(label,index) in labels" :key="label" :class="{active:stageIndex===index,complete:stageIndex>index}"><i><UiIcon v-if="stageIndex>index" name="check" :size="10"/><template v-else>{{index+1}}</template></i>{{label}}</li></ol>
  <AiReplyText v-if="progress.text" class="ai-progress-preview" :text="progress.text"><span v-if="progress.stage==='generating'" class="ai-writing-cursor" aria-hidden="true"></span></AiReplyText>
  <div v-else class="ai-progress-placeholder" aria-hidden="true"><span></span><span></span><span></span></div>
  <p class="ai-progress-note">{{disconnected?'进度连接暂时中断，正在重连；你的消息已保留。':elapsed>=15&&!progress.text?'请求仍在处理中，你可以继续补充情况；医生仍可随时接诊。':'生成中的内容尚未完成，最终请由医生核实。'}}</p>
 </section>
</template>
<style scoped>
.assistant-progress{position:relative;max-width:860px;margin:8px 0 22px 37px;padding:17px 19px;background:#fff;border:1px solid #e5dff5;border-radius:12px;box-shadow:0 3px 15px #675a9005}.assistant-progress header{display:flex;align-items:center;gap:10px}.progress-mark{width:32px;height:32px;background:#f0edfc;color:#7d6bb4;border-radius:9px;display:grid;place-items:center;flex:none}.assistant-progress header>div{display:flex;flex-direction:column;gap:5px;min-width:0;flex:1}.assistant-progress strong{font-weight:600;color:#625480;font-size:13px;line-height:1.5}.assistant-progress header small{font-size:10px;color:#a095b8}.assistant-progress time{font-size:10px;color:#9b92ad;white-space:nowrap}.ai-progress-steps{display:flex;gap:0;list-style:none;margin:17px 0 16px;padding:0}.ai-progress-steps li{display:flex;align-items:center;gap:6px;flex:1;font-size:10px;color:#a4aabc;position:relative}.ai-progress-steps i{display:grid;place-items:center;width:18px;height:18px;border-radius:50%;border:1px solid #e6e8f1;font-size:9px;font-style:normal;flex:none;background:#fff}.ai-progress-steps .active{color:#7964b4}.ai-progress-steps .active i{border-color:#c2b3eb;background:#f3efff;box-shadow:0 0 0 3px #f5f2fc}.ai-progress-steps .complete{color:#8b7daf}.ai-progress-steps .complete i{border-color:#d8d0ec;background:#f7f4fd}.ai-progress-preview{white-space:pre-wrap;overflow-wrap:anywhere;font-size:14px;line-height:1.95;color:#655d7e;margin:0}.ai-writing-cursor{display:inline-block;width:3px;height:14px;margin-left:4px;border-radius:2px;background:#9a84cf;vertical-align:middle;animation:ai-cursor 1s ease-in-out infinite}.ai-progress-placeholder{display:grid;gap:9px;margin:6px 0 17px}.ai-progress-placeholder span{height:8px;width:91%;border-radius:5px;background:linear-gradient(90deg,#f1eef8,#e6e0f2,#f1eef8);background-size:200% 100%;animation:ai-loading 2s ease-in-out infinite}.ai-progress-placeholder span:nth-child(2){width:74%}.ai-progress-placeholder span:last-child{width:47%}.ai-progress-note{border-top:1px solid #f0ecf7;padding-top:12px;margin:13px 0 0;font-size:10px;line-height:1.7;color:#a097b1}@keyframes ai-loading{to{background-position:-200% 0}}@keyframes ai-cursor{50%{opacity:.2}}@media(prefers-reduced-motion:reduce){.ai-writing-cursor,.ai-progress-placeholder span{animation:none}}@media(max-width:760px){.assistant-progress{margin-left:29px;padding:13px 12px}.assistant-progress header{gap:7px}.progress-mark{width:27px;height:27px}.assistant-progress strong{font-size:11px}.assistant-progress time{font-size:9px}.assistant-progress header small{font-size:9px}.ai-progress-steps{gap:4px;margin:15px 0}.ai-progress-steps li{font-size:9px;gap:4px}.ai-progress-steps i{width:15px;height:15px;font-size:8px}.ai-progress-preview{font-size:13px;line-height:1.9}.ai-progress-note{font-size:9px}}
</style>
