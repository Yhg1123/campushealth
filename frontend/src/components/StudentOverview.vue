<script setup>
// 【前端】【学生工作台】汇总个人待办、预约与健康信息，提供常用操作入口。
import {isArchivedReport} from '../report-consultation.mjs'
import StudentHome from '../mobile/StudentHome.vue'
import {computed,ref} from 'vue'
import UiIcon from './UiIcon.vue'
import TableAction from './TableAction.vue'
import StatusTag from './StatusTag.vue'
import ActivityPoster from './ActivityPoster.vue'
import PosterDetails from './PosterDetails.vue'
import {state,currentUser,navigate,DEMO_DAY,userName} from '../store'
import {checkupGuide} from '../checkup-guide.mjs'

defineProps({mobile:Boolean,banner:Object,bannerCount:Number,bannerIndex:Number})
const emit=defineEmits(['appointments','surveys','survey','consult','followup','poster'])
const detail=ref(null)
function posterAction(poster){detail.value=null;if(poster.kind==='notice')detail.value=poster;else emit('poster',poster)}
const today=computed(()=>state.serverDate||DEMO_DAY)
// 【前端】【问诊复核】近七天的复诊提醒可直达原会话，历史意见始终保存在问诊列表。
const revisitAdvice=computed(()=>state.consultations.filter(c=>{
 if(c.studentId!==currentUser.value.id||c.closureDecision!=='建议复诊'||!c.closureReviewedAt)return false
 const elapsed=Date.parse(today.value)-Date.parse(c.closureReviewedAt.slice(0,10))
 return elapsed>=0&&elapsed<7*86400000
}).sort((a,b)=>b.closureReviewedAt.localeCompare(a.closureReviewedAt)))
const myAppointments=computed(()=>state.appointments.filter(item=>item.studentId===currentUser.value.id))
const arrangement=appointment=>checkupGuide(state,state.schedules.find(slot=>slot.id===appointment.scheduleId),appointment)
// 【前端】【健康首页】学生首页按本人预约、进行中问诊和待填问卷整理健康安排。
const upcoming=computed(()=>myAppointments.value.filter(appointment=>{
 const guide=arrangement(appointment)
 return !appointment.arrivedAt&&!appointment.isSimulated&&['待确认','已确认'].includes(appointment.status)&&guide.date&&(guide.date>today.value||(guide.date===today.value&&(!state.serverTime||guide.end?.slice(0,5)>state.serverTime.slice(0,5))))
}).sort((a,b)=>{const x=arrangement(a),y=arrangement(b);return `${x.date} ${x.start}`.localeCompare(`${y.date} ${y.start}`)}))
const liveConsultations=computed(()=>state.consultations.filter(item=>item.studentId===currentUser.value.id&&!item.isSimulated&&['待接诊','进行中'].includes(item.status)).sort((a,b)=>(b.messages?.at(-1)?.at||b.createdAt).localeCompare(a.messages?.at(-1)?.at||a.createdAt)))
const submissions=computed(()=>state.submissions.filter(item=>item.studentId===currentUser.value.id&&!item.isSimulated))
const pendingSurveys=computed(()=>state.surveys.filter(survey=>survey.status==='已发布'&&survey.start<=today.value&&survey.end>=today.value&&!submissions.value.some(item=>item.surveyId===survey.id&&item.version===survey.version&&['待审核','已通过'].includes(item.status))).sort((a,b)=>a.end.localeCompare(b.end)||a.id.localeCompare(b.id)))
const records=computed(()=>state.records.filter(item=>item.studentId===currentUser.value.id).sort((a,b)=>b.date.localeCompare(a.date)||b.id.localeCompare(a.id)))
const latestReport=computed(()=>records.value
 .filter(r=>isArchivedReport(r,state.appointments))
 .sort((a,b)=>b.reportedAt-a.reportedAt)[0])
const nextAppointment=computed(()=>upcoming.value[0])
const nextConsultation=computed(()=>liveConsultations.value[0])
const nextSurvey=computed(()=>pendingSurveys.value[0])
const nextGuide=computed(()=>nextAppointment.value?arrangement(nextAppointment.value):null)
const taskCount=computed(()=>upcoming.value.length+liveConsultations.value.length+pendingSurveys.value.length)
const shortDate=value=>value?`${Number(value.slice(5,7))}月${Number(value.slice(8,10))}日`:''
function openAppointment(){emit('appointments',{view:nextAppointment.value?'mine':'available',id:nextAppointment.value?.id})}
function openConversation(){if(nextConsultation.value)navigate('consultations',{consultation:nextConsultation.value.id});else emit('consult')}
// 【前端】功能模块 · 校园健康服务与系统界面美化
const shortcuts=computed(()=>[
 {id:'appointments',label:'体检安排',icon:'calendar',color:'blue',count:upcoming.value.length,unit:'项即将到来',action:upcoming.value.length?'查看我的安排':'选择日期与时段',run:openAppointment},
 {id:'consultations',label:'健康问诊',icon:'chat',color:'teal',count:liveConsultations.value.length,unit:'个正在沟通',action:liveConsultations.value.length?'继续查看消息':'向医生发起问诊',run:openConversation},
 {id:'surveys',label:'健康问卷',icon:'clipboard',color:'purple',count:pendingSurveys.value.length,unit:'份可以填写',action:'查看并填写问卷',run:()=>emit('surveys')},
 {id:'records',label:'健康档案',icon:'folder',color:'amber',count:records.value.length,unit:'条已保存记录',action:'打开我的健康档案',run:()=>navigate('records')}
])
</script>

<template>
 <div v-if="revisitAdvice.length" class="notice revisit-alert">
  <UiIcon name="chat" :size="18"/><p>近 7 天有 {{revisitAdvice.length}} 条问诊收到医生的复诊建议</p>
  <button class="btn btn-small btn-soft" @click="navigate('consultations',{consultation:revisitAdvice[0].id})">查看复诊建议</button>
 </div>
 <StudentHome v-if="mobile" :report="latestReport" :student-name="state.profile.name" :duty="state.doctorAvailability.filter(d=>d.onDuty).length"
  :doctor-name="nextConsultation?.doctorId?userName(nextConsultation.doctorId):''" :today="today" :appointment="nextAppointment" :guide="nextGuide" :conversation="nextConsultation"
  :survey="nextSurvey" :pending="pendingSurveys.length" @appointments="emit('appointments',$event)" @consult="openConversation"
  @survey="emit('survey',$event)" @followup="emit('followup')">
   <ActivityPoster v-if="bannerCount" :banner="banner" class="welcome-hero home-banner" :data-banner-count="bannerCount" :data-banner-index="bannerIndex" @action="posterAction" @details="detail=$event"/>
   <PosterDetails v-if="detail" :poster="detail" @close="detail=null" @action="posterAction"/>
 </StudentHome>
 <div v-else class="student-home" aria-label="个人健康工作台">
  <div class="home-top-grid">
   <ActivityPoster :banner="banner" class="welcome-hero home-banner" :data-banner-count="bannerCount" :data-banner-index="bannerIndex" @action="posterAction" @details="detail=$event"/>
   <PosterDetails v-if="detail" :poster="detail" @close="detail=null" @action="posterAction"/>
   <section class="panel home-agenda" aria-label="我的健康安排">
    <div class="home-agenda-heading"><div><span class="home-eyebrow">健康事项</span><h2>我的健康安排</h2></div><span class="home-task-count">{{taskCount?`${taskCount} 项待处理`:'安排已更新'}}</span></div>
    <div class="home-agenda-list">
     <button v-if="nextAppointment" type="button" class="home-agenda-item" data-home-task="appointment" :aria-label="`查看体检安排：${nextGuide.typeName}`" @click="openAppointment"><span class="home-task-icon blue"><UiIcon name="calendar" :size="20"/></span><span class="home-task-copy"><strong>{{nextGuide.typeName||'体检预约'}}</strong><span>{{shortDate(nextGuide.date)}} {{nextGuide.start?.slice(0,5)}}–{{nextGuide.end?.slice(0,5)}}<i>·</i>{{nextGuide.checkinLocation||nextGuide.hospitalName}}</span></span><StatusTag :value="nextAppointment.status"/><UiIcon name="chevron" :size="17"/></button>
     <button v-if="nextConsultation" type="button" class="home-agenda-item" data-home-task="consultation" aria-label="继续查看问诊消息" @click="openConversation"><span class="home-task-icon teal"><UiIcon name="chat" :size="20"/></span><span class="home-task-copy"><strong>{{nextConsultation.subject}}</strong><span>{{nextConsultation.doctorId?userName(nextConsultation.doctorId):'等待医生接诊'}}<i>·</i>{{nextConsultation.messages?.at(-1)?.sender==='学生'?'已发送，可继续补充情况':'已有回复，点击查看沟通内容'}}</span></span><span class="home-task-link">查看消息</span><UiIcon name="chevron" :size="17"/></button>
     <button v-if="nextSurvey" type="button" class="home-agenda-item" data-home-task="survey" :aria-label="`填写问卷：${nextSurvey.title}`" @click="emit('survey',nextSurvey.id)"><span class="home-task-icon purple"><UiIcon name="clipboard" :size="20"/></span><span class="home-task-copy"><strong>{{nextSurvey.title}}</strong><span>{{shortDate(nextSurvey.end)}} 截止<i>·</i>{{nextSurvey.questions.length}} 道题目，预计 {{Math.max(2,Math.ceil(nextSurvey.questions.length*.35))}} 分钟</span></span><span class="home-task-link">去填写</span><UiIcon name="chevron" :size="17"/></button>
     <div v-if="!taskCount" class="home-agenda-empty"><span class="home-task-icon teal"><UiIcon name="check" :size="23"/></span><div><strong>暂时没有待处理安排</strong><p>可以预约一次体检，或记录今天的健康变化。</p></div></div>
    </div>
    <div class="home-agenda-footer"><span>{{upcoming.length>1?`还有 ${upcoming.length-1} 项体检安排，可在预约列表查看`:'按最近安排展示，可直接进入对应事项'}}</span><button type="button" @click="emit('appointments',{view:upcoming.length?'mine':'available'})">{{upcoming.length?'全部体检安排':'预约一次体检'}}<UiIcon name="arrow" :size="13"/></button></div>
   </section>
  </div>
  <div class="home-shortcuts" role="group" aria-label="可直接办理的健康服务"><button v-for="item in shortcuts" :key="item.id" type="button" class="panel home-shortcut" :data-home-action="item.id" :aria-label="item.action" @click="item.run"><div class="home-shortcut-head"><span class="home-task-icon" :class="item.color"><UiIcon :name="item.icon" :size="20"/></span><span>{{item.label}}</span><UiIcon name="arrow" :size="15"/></div><div class="home-shortcut-count"><strong>{{item.count}}</strong><span>{{item.unit}}</span></div><span class="home-shortcut-action">{{item.action}}</span></button></div>
  <div class="home-bottom-grid">
   <section class="panel home-records" aria-label="最近健康记录"><div class="panel-head"><div><h2>最近健康记录</h2><p>点开一条记录，查看完整内容</p></div><TableAction @click="navigate('records')" tone="neutral">全部档案<UiIcon name="chevron" :size="14"/></TableAction></div><div class="home-records-list"><button v-for="record in records.slice(0,3)" :key="record.id" type="button" class="home-record" :data-home-record="record.id" @click="navigate('records',{source:record.sourceId})"><span class="home-task-icon" :class="record.type==='体检结果'?'blue':'teal'"><UiIcon :name="record.type==='体检结果'?'pulse':record.type==='健康问诊'?'chat':'clipboard'" :size="18"/></span><span class="home-task-copy"><strong>{{record.title||'健康记录'}}</strong><span>{{record.values?.recommendConsultation?'体检结果 · 医生建议问诊':record.type}}<i>·</i>{{record.isSimulated?'预置记录':record.operator}}</span></span><time>{{shortDate(record.date)}}</time><UiIcon name="chevron" :size="15"/></button><div v-if="!records.length" class="home-records-empty">完成体检、问诊或问卷审核后，记录会显示在这里。</div></div></section>
   <section class="panel home-followup" aria-label="我的健康跟进"><div class="panel-head"><div><h2>继续关注自己</h2><p>把变化记下来，回顾自己的状态</p></div><UiIcon name="heart" :size="19"/></div><div class="home-followup-actions"><button type="button" @click="emit('followup')"><span class="home-task-icon teal"><UiIcon name="edit" :size="19"/></span><span><strong>记录今天的情况</strong><small>更新当前关注，补充一次健康跟进</small></span><UiIcon name="chevron" :size="16"/></button><button type="button" @click="navigate('assessments')"><span class="home-task-icon blue"><UiIcon name="chart" :size="19"/></span><span><strong>查看我的评估</strong><small>查看维度分数、历史变化与三餐食谱</small></span><UiIcon name="chevron" :size="16"/></button></div></section>
  </div>
 </div>
</template>

<style scoped>
.student-home{display:grid;gap:20px}.home-top-grid{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1.2fr);gap:20px;align-items:stretch}.home-agenda{min-width:0;padding:23px 24px 15px}.home-agenda-heading{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:14px}.home-eyebrow{font-size:9px;letter-spacing:1.8px;color:#8ca1bf}.home-agenda h2{font-size:19px;color:#203b5b;margin:6px 0 0}.home-task-count{padding:6px 9px;border:1px solid #e1eaf9;border-radius:7px;color:#7290b8;background:#f6f9ff;font-size:10px;white-space:nowrap}.home-agenda-list{display:grid;gap:2px}.home-agenda-item{width:100%;display:flex;align-items:center;gap:12px;padding:14px 0;text-align:left;border:0;border-bottom:1px solid #edf1f8;background:transparent;min-width:0;cursor:pointer}.home-agenda-item:hover .home-task-copy strong{color:#2f6fed}.home-agenda-item>svg:last-child{color:#a3b4cb;flex:none}.home-task-icon{display:grid;place-items:center;width:36px;height:36px;border-radius:10px;background:#edf4ff;color:#5289ed;flex:none}.home-task-icon.teal{background:#eaf7f5;color:#37a397}.home-task-icon.purple{background:#f2effc;color:#9b83cf}.home-task-icon.amber{background:#fff5e7;color:#d79c4a}.home-task-copy{display:flex;flex-direction:column;gap:6px;min-width:0;flex:1}.home-task-copy strong{font-size:13px;color:#34516f;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;line-height:1.5}.home-task-copy>span{font-size:10px;color:#93a2b7;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;line-height:1.5}.home-task-copy i{font-style:normal;padding:0 6px;color:#b2bfd0}.home-task-link{font-size:10px;color:#668cbd;white-space:nowrap}.home-agenda-footer{display:flex;justify-content:space-between;align-items:center;gap:10px;margin-top:14px;color:#a0adbe;font-size:9px;line-height:1.7}.home-agenda-footer button{display:flex;align-items:center;gap:5px;white-space:nowrap;font-size:10px;color:#658cc2}.home-agenda-empty{display:flex;align-items:center;gap:13px;min-height:180px}.home-agenda-empty strong{font-size:14px;color:#405d7c}.home-agenda-empty p{font-size:12px;color:#9aa9bb;line-height:1.8;margin-top:7px}.student-home .home-banner{margin:0;min-width:0;min-height:275px;padding:30px 29px;display:flex;align-items:center;border-radius:12px}.student-home .home-banner h2{font-size:24px;line-height:1.55;max-width:310px}.student-home .home-banner p{font-size:12px;max-width:290px}.home-banner .banner-photo{object-position:65% center}.home-shortcuts{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:15px}.home-shortcut{min-width:0;padding:18px 20px;text-align:left;cursor:pointer;border-color:#e2eaf6;transition:border-color .2s,box-shadow .2s}.home-shortcut:hover{border-color:#b5cdf5;box-shadow:0 5px 16px #24497608}.home-shortcut-head{display:flex;align-items:center;gap:10px;color:#6781a2;font-size:12px}.home-shortcut-head .home-task-icon{width:32px;height:32px;border-radius:9px}.home-shortcut-head>svg:last-child{margin-left:auto;color:#9db3d0}.home-shortcut-count{display:flex;align-items:baseline;gap:9px;margin:11px 0 6px}.home-shortcut-count strong{font-size:27px;line-height:1.3;color:#264563;font-weight:650}.home-shortcut-count>span{font-size:10px;color:#96a6ba}.home-shortcut-action{font-size:10px;color:#7f9cc3}.home-bottom-grid{display:grid;grid-template-columns:minmax(0,1.45fr) minmax(0,1fr);gap:20px;align-items:start}.home-records .panel-head,.home-followup .panel-head{padding:21px 23px}.home-records .panel-head p,.home-followup .panel-head p{font-size:11px;color:#92a3b8;line-height:1.7;margin-top:6px}.home-records-list{padding:0 23px 7px}.home-record{display:flex;align-items:center;gap:11px;width:100%;padding:18px 0;text-align:left;border:0;border-bottom:1px solid #edf1f7;background:transparent;cursor:pointer}.home-record:last-child{border-bottom:0}.home-record:hover strong{color:#2f6fed}.home-record .home-task-icon{width:33px;height:33px;border-radius:9px}.home-record>time{font-size:10px;white-space:nowrap;color:#a1aec0}.home-record>svg:last-child{color:#a4b4c9;flex:none}.home-records-empty{font-size:12px;color:#9cabbc;line-height:1.8;padding:30px 0}.home-followup-actions{padding:3px 22px 9px}.home-followup-actions>button{display:flex;align-items:center;gap:11px;text-align:left;width:100%;padding:18px 0;border:0;border-bottom:1px solid #edf1f7;background:transparent;cursor:pointer}.home-followup-actions>button:last-child{border:0}.home-followup-actions>button>span:nth-child(2){display:flex;flex-direction:column;gap:7px;min-width:0;flex:1}.home-followup-actions strong{font-size:12px;color:#3d5e80;font-weight:600}.home-followup-actions small{font-size:10px;color:#97a7ba;line-height:1.7}.home-followup-actions>button>svg:last-child{color:#a6b8cf;flex:none}.home-followup-actions>button:hover strong{color:#2f6fed}
@media(max-width:1180px){.home-top-grid{grid-template-columns:minmax(0,1fr) minmax(0,1.25fr)}.home-agenda{padding:20px 18px 14px}.home-task-link{display:none}.student-home .home-banner{padding:25px 22px}.student-home .home-banner h2{font-size:21px}.home-shortcut{padding:16px}.home-shortcut-head{gap:7px;font-size:11px}.home-shortcut-count{gap:6px}}
@media(max-width:900px){.home-top-grid{grid-template-columns:1fr}.student-home .home-banner{min-height:170px;padding:24px}.student-home .home-banner h2{max-width:420px;font-size:22px;margin:8px 0}.student-home .home-banner p{max-width:400px}.home-shortcuts{grid-template-columns:repeat(2,minmax(0,1fr))}.home-bottom-grid{grid-template-columns:1fr}}
@media(max-width:600px){.student-home{gap:15px}.home-top-grid{gap:15px}.home-agenda{padding:18px 15px 13px}.home-agenda-heading{margin-bottom:9px}.home-agenda h2{font-size:17px}.home-agenda-item{gap:9px;padding:13px 0}.home-task-icon{width:32px;height:32px;border-radius:9px}.home-task-copy strong{font-size:12px}.home-task-copy>span{font-size:9px}.home-agenda-footer{align-items:flex-start}.home-agenda-footer>span{max-width:170px}.home-task-count{font-size:9px}.home-shortcuts{gap:11px}.home-shortcut{padding:14px}.home-shortcut-count strong{font-size:25px}.home-shortcut-count>span{font-size:9px}.home-shortcut-head{font-size:11px}.home-shortcut-head>svg:last-child{width:13px}.home-shortcut-head .home-task-icon{width:29px;height:29px}.home-records .panel-head,.home-followup .panel-head{padding:18px}.home-records-list{padding:0 17px 5px}.home-record{gap:9px}.home-record>time{font-size:9px}.home-followup-actions{padding:0 18px 8px}.student-home .home-banner{padding:21px;min-height:180px}.student-home .home-banner h2{font-size:20px;max-width:240px}.home-banner .eyebrow{font-size:8px}}
@media(max-width:760px){
 .student-home,.home-top-grid,.home-bottom-grid{gap:13px}
 .student-home .home-banner:not(.full-poster){min-height:158px;padding:17px}
 .student-home .home-banner:not(.full-poster) :deep(.banner-content h2){font-size:20px;line-height:1.4;margin:6px 0}
 .student-home .home-banner:not(.full-poster) :deep(.banner-content p){margin-bottom:10px}
 .student-home .home-banner :deep(.hero-cta){min-height:44px}
 .home-eyebrow,.home-agenda-footer>span{display:none}
 .home-agenda h2{margin:0}
 .home-task-copy strong{font-size:13px;white-space:normal;overflow-wrap:anywhere}
 .home-task-copy>span{font-size:11px;color:#617892;white-space:normal;overflow-wrap:anywhere}
 .home-agenda-footer{justify-content:flex-end;margin-top:4px}
 .home-agenda-footer button{min-height:44px;color:#2f62ab;font-size:12px}
 .home-agenda-empty{min-height:82px}
 .home-shortcuts{gap:10px}
 .home-shortcut{padding:13px}
 .home-shortcut-head{font-size:12px;color:#48617e}
 .home-shortcut-count{margin:8px 0 5px;flex-wrap:wrap;gap:2px 6px}
 .home-shortcut-count>span{font-size:10px;color:#617892}
 .home-shortcut-action{font-size:11px;color:#486da7}
}
@media(prefers-reduced-motion:reduce){.home-shortcut{transition:none}}
</style>

<style scoped>
.revisit-alert{margin:0 0 14px;align-items:center;flex-wrap:wrap}
.revisit-alert p{flex:1;min-width:110px}
</style>
