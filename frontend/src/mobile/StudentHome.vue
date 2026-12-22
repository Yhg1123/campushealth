<script setup>
// 【前端】【学生工作台】汇总手机端个人待办和常用健康服务入口。
import UiIcon from '../components/UiIcon.vue'
import ClinicArtwork from './ClinicArtwork.vue'
import {dateLabel,weekday} from '../booking-utils.mjs'
import {navigate} from '../store'

const props=defineProps({studentName:String,report:Object,duty:Number,doctorName:String,today:String,appointment:Object,guide:Object,conversation:Object,survey:Object,pending:Number})
const emit=defineEmits(['appointments','consult','survey','followup'])
const services=[
  ['doctors','找医生','hospital'],['appointments','约体检','calendar'],
  ['consultations','在线问诊','chat'],['records','查档案','folder']
]
function service(page){
  if(page==='appointments')emit('appointments')
  else if(page==='consultations')emit('consult')
  else navigate(page)
}
function visit(){
  emit('appointments',props.appointment?{view:'mine',id:props.appointment.id}:{view:'available'})
}
</script>

<template>
 <div class="pocket-home">
  <header><h1>你好，{{studentName}}</h1><time>{{dateLabel(today)}}　{{weekday(today)}}</time></header>
  <div class="visit-sheet">
   <button type="button" class="visit-ticket" data-mobile-visit @click="visit">
    <ClinicArtwork/>
    <template v-if="appointment">
     <span class="ticket-caption">下次体检 <b>{{appointment.status}}</b></span>
     <strong>{{guide.date===today?'今天':dateLabel(guide.date)}} {{guide.start?.slice(0,5)}}–{{guide.end?.slice(0,5)}}</strong>
     <span class="ticket-place">{{guide.typeName}}{{guide.team?' · '+guide.team.name:''}} · {{guide.checkinLocation||guide.hospitalName}}</span>
     <span class="ticket-action">{{appointment.status==='待确认'?'查看预约进度':'查看到场指引'}}<UiIcon name="arrow" :size="15"/></span>
    </template>
    <template v-else>
     <span class="ticket-caption">校园体检</span>
     <strong>预约一次检查</strong>
     <span class="ticket-place">按科室、项目或时间选排班</span>
     <span class="ticket-action">查看可约时段<UiIcon name="arrow" :size="15"/></span>
    </template>
   </button>
   <nav aria-label="常用健康服务">
    <button v-for="[page,label,icon] in services" :key="page" :data-mobile-service="page" @click="service(page)">
     <span><UiIcon :name="icon" :size="23"/></span>{{label}}
    </button>
   </nav>
  </div>
  <section class="pocket-list">
   <header><h2>我的安排</h2><button @click="emit('appointments',{view:'mine'})">我的预约<UiIcon name="chevron" :size="14"/></button></header>
   <button v-if="conversation" class="pocket-row" data-home-task="consultation" @click="emit('consult')">
    <UiIcon name="chat"/><span><strong>{{conversation.subject}}</strong><small>{{doctorName||'等待医生接诊'}} · {{conversation.status}}</small></span>查看消息<UiIcon name="chevron" :size="15"/>
   </button>
   <button class="pocket-row" data-home-task="survey" @click="survey?emit('survey',survey.id):navigate('surveys')">
    <UiIcon name="clipboard"/><span><strong>{{survey?.title||'健康问卷'}}</strong><small>{{survey?dateLabel(survey.end)+' 截止 · '+pending+' 份待填':'查看问卷、回答和审核意见'}}</small></span>{{survey?'去填写':'查看'}}<UiIcon name="chevron" :size="15"/>
   </button>
   <button class="pocket-row" @click="navigate('doctors',{duty:duty?'1':''})"><UiIcon name="hospital"/><span><strong>{{duty?duty+' 位医生在岗':'校医接诊安排'}}</strong><small>{{duty?'查看接诊地点和结束时间':'当前暂无医生签到，可查看后续排班'}}</small></span>找医生<UiIcon name="chevron" :size="15"/></button>
  </section>
  <slot/>
  <section class="pocket-list">
   <header><h2>我的健康</h2><button @click="navigate('records')">全部档案<UiIcon name="chevron" :size="14"/></button></header>
   <button v-if="report" class="pocket-row" @click="navigate('records',{source:report.sourceId})">
    <UiIcon name="pulse"/><span><strong>最新体检报告</strong><small>{{report.date}} · {{report.values?.recommendConsultation?'医生建议问诊':'查看结果与检查摘要'}}</small></span><UiIcon name="chevron" :size="15"/>
   </button>
   <button class="pocket-row" @click="navigate('assessments')"><UiIcon name="chart"/><span><strong>健康评级与风险提示</strong><small>查看问卷评估结果和历次变化</small></span><UiIcon name="chevron" :size="15"/></button>
   <button class="pocket-row" @click="navigate('surveys',{view:'mine'})"><UiIcon name="clipboard"/><span><strong>我的问卷回答</strong><small>查看提交记录与医生审核意见</small></span><UiIcon name="chevron" :size="15"/></button>
   <button class="pocket-row" @click="emit('followup')"><UiIcon name="edit"/><span><strong>记录今天的情况</strong><small>补充症状变化，继续跟进</small></span><UiIcon name="chevron" :size="15"/></button>
  </section>
 </div>
</template>

<style scoped>
.pocket-home {display:grid;grid-template-columns:minmax(0,1fr);gap:14px}
header {display:flex;align-items:center;justify-content:space-between;gap:10px}
h1,h2 {margin:0;color:#132e50;font-weight:700;overflow-wrap:anywhere}
h1 {font-size:21px}
time {flex:none;font-size:12px;color:#526b89}
.visit-sheet,.pocket-list {border-radius:19px;background:#fff;box-shadow:0 4px 16px #20437609}
.visit-ticket {position:relative;isolation:isolate;overflow:hidden;display:flex;align-items:flex-start;flex-direction:column;justify-content:center;width:100%;min-height:172px;padding:18px 0 18px 18px;border-radius:19px;text-align:left;color:white;background:linear-gradient(118deg,#164cbf 0%,#2769df 54%,#56aff3 100%);gap:7px}
.clinic-art {position:absolute;bottom:0;right:0;width:min(40%,180px);z-index:-1}
.ticket-caption,.ticket-place {font-size:13px;line-height:1.5;color:#f4faff}
.ticket-caption b {font-size:11px;background:#ffffff28;padding:3px 7px;border-radius:6px;margin-left:5px}
.visit-ticket strong {font-size:clamp(17px,5.35vw,22px);font-weight:700;line-height:1.4;font-variant-numeric:tabular-nums}
.ticket-place {max-width:61%;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;overflow-wrap:anywhere}
.ticket-action {display:flex;align-items:center;gap:9px;background:#fff;color:#1953bb;font-size:13px;font-weight:650;padding:9px 13px;border-radius:10px;margin-top:5px}
nav {display:grid;grid-template-columns:repeat(4,minmax(0,1fr));padding:14px 6px}
nav button {color:#203755;font-size:13px;display:grid;justify-items:center;gap:6px;font-weight:550}
nav button span {display:grid;place-items:center;width:43px;height:43px;border-radius:15px;background:#def7f4;color:#008979}
nav button:nth-child(2) span {background:#e6efff;color:#2766df}
nav button:nth-child(3) span {background:#eeeaff;color:#7555cc}
nav button:nth-child(4) span {background:#fff1dc;color:#c7720e}
.pocket-list {padding:4px 17px 6px}
.pocket-list h2 {font-size:17px}
.pocket-list header button,.pocket-row {min-height:44px;display:flex;align-items:center;font-size:12px;color:#235fc8;gap:3px}
.pocket-row {width:100%;text-align:left;padding:13px 0;gap:6px}
.pocket-row+.pocket-row {border-top:1px solid #edf1f7}
.pocket-row>svg:first-child {color:#3873de;margin-right:5px;flex:none}
.pocket-row:nth-child(3)>svg:first-child {color:#7957ce}
.pocket-row:last-child>svg:first-child {color:#129883}
.pocket-row>svg:last-child {color:#94a6bc;flex:none}
.pocket-row span {flex:1;min-width:0;display:grid;gap:4px}
.pocket-row strong,.pocket-row small {white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.pocket-row strong {font-size:14px;color:#203858;font-weight:600}
.pocket-row small {font-size:12px;color:#627490}
button:active {opacity:.78}
</style>
