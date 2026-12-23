<script setup>
// 【前端】【医生工作台】汇总预约、问诊、问卷及体检待办，定位对应任务。
import {computed, ref} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import DoctorAttendance from './DoctorAttendance.vue'
import AppointmentNotices from './AppointmentNotices.vue'
import {useDoctorAppointments} from '../use-doctor-appointments'
import {state,currentUser,hospitalName,userName,typeName,navigate,DEMO_DAY} from '../store'

const props=defineProps({
  waiting:Array,active:Array,schedules:Array,pending:Number,exams:Number,consultationTitle:Function
})
const emit=defineEmits(['task','accept','open'])
const today=computed(()=>state.serverDate||DEMO_DAY)
const dateLabel=computed(()=>new Date(today.value+'T12:00:00').toLocaleDateString('zh-CN',{dateStyle:'full'}))
const {entries,matches,count}=useDoctorAppointments()
// 【前端】 【医生工作台】分别统计问诊、预约、体检录入与问卷审核的待办，点击后进入对应队列。
const tasks=computed(()=>[
  {id:'waiting',label:'待接诊',icon:'chat',value:props.waiting.length},
  {id:'active',label:'进行中问诊',icon:'users',value:props.active.length},
  {id:'pending',label:'预约待确认',icon:'calendar',value:count('pending')},
  {id:'today',label:'今日体检',icon:'clock',value:count('today')},
  {id:'results',label:'结果待录入',icon:'pulse',value:props.exams},
  {id:'review',label:'问卷待审核',icon:'clipboard',value:props.pending}
])
function openTask(key){
  if(key==='pending'||key==='today') navigate('appointments',{phase:key})
  else emit('task',key)
}

// 优先展示待接诊，空闲时显示跟进中的对话。轮询更新不覆盖医生手动选择的列表。
const selectedQueue=ref('')
const queue=computed(()=>selectedQueue.value||(props.waiting.length||!props.active.length?'waiting':'active'))
const lastContact=c=>c.messages?.at(-1)?.at||c.createdAt
const conversations=computed(()=>queue.value==='waiting'
  ? [...props.waiting].sort((a,b)=>a.createdAt.localeCompare(b.createdAt))
  : [...props.active].sort((a,b)=>lastContact(b).localeCompare(lastContact(a))))
function timeLabel(c){
  const stamp=queue.value==='waiting'?c.createdAt:lastContact(c)
  return stamp.startsWith(today.value)?'今天 '+stamp.slice(11,16):stamp.slice(5,16)
}
const selectedPhase=ref('')
const phase=computed(()=>selectedPhase.value||(!count('today')&&count('pending')?'pending':'today'))
const bookings=computed(()=>entries.value.filter(row=>matches(row,phase.value)))
function openBooking(row){
  navigate(row.stage==='ready'?'results':'appointments',{appointment:row.a.id,phase:row.stage==='ready'?'ready':phase.value})
}
const expanded=ref(false)
const shifts=computed(()=>expanded.value?props.schedules:props.schedules.slice(0,4))
</script>

<template>
  <div class="doctor-overview">
    <header class="work-heading">
      <h1>医生工作台</h1>
      <span>{{hospitalName(currentUser.hospitalId)}}</span>
      <time :datetime="today"><UiIcon name="calendar" :size="16"/>{{dateLabel}}</time>
    </header>
    <section class="work-queue" aria-label="待办工作">
      <button v-for="task in tasks" :key="task.id" :data-task="task.id" @click="openTask(task.id)">
        <span><UiIcon :name="task.icon" :size="17"/>{{task.label}}</span>
        <strong>{{task.value}}</strong><UiIcon name="chevron" :size="16"/>
      </button>
    </section>
    <button v-if="state.riskReviews.some(r=>r.status!=='已完成')" class="review-reminder" @click="navigate('predictions')"><UiIcon name="shield" :size="17"/>风险复核 {{state.riskReviews.filter(r=>r.status==='待复核').length}} · 随访中 {{state.riskReviews.filter(r=>r.dueOn).length}}<span>查看任务 →</span></button>
    <div class="work-columns">
      <div class="work-stack">
        <section class="panel work-list consultation-queue" aria-label="问诊队列">
          <header>
            <h2>问诊队列</h2>
            <div class="view-switch">
              <button :aria-pressed="queue==='waiting'" @click="selectedQueue='waiting'">待接诊</button>
              <button :aria-pressed="queue==='active'" @click="selectedQueue='active'">进行中</button>
            </div>
            <button class="more" @click="openTask(queue)">查看全部<UiIcon name="chevron" :size="14"/></button>
          </header>
          <article v-for="c in conversations.slice(0,4)" :key="c.id" class="work-row" :data-visit="c.id">
            <button class="visit-link" @click="emit('open',c.id)">
              <span class="person">{{userName(c.studentId).slice(0,1)}}</span>
              <span class="row-copy">
                <strong>{{consultationTitle(c)}}</strong>
                <small>{{userName(c.studentId)}} · {{timeLabel(c)}}</small>
              </span>
            </button>
            <button v-if="queue==='waiting'" class="btn btn-small btn-primary" @click="emit('accept',c)">立即接诊</button>
            <button v-else class="btn btn-small btn-soft" @click="emit('open',c.id)">继续问诊</button>
          </article>
          <p v-if="!conversations.length" class="no-items"><UiIcon name="chat"/>{{queue==='waiting'?'暂无待接诊的问诊':'暂无进行中的问诊'}}</p>
        </section>
        <section class="panel work-list booking-queue" aria-label="体检预约概览">
          <header>
            <h2>体检预约</h2>
            <div class="view-switch">
              <button :aria-pressed="phase==='today'" @click="selectedPhase='today'">今日安排</button>
              <button :aria-pressed="phase==='pending'" @click="selectedPhase='pending'">待确认</button>
            </div>
            <button class="more" @click="openTask(phase)">查看全部<UiIcon name="chevron" :size="14"/></button>
          </header>
          <article v-for="row in bookings.slice(0,4)" :key="row.a.id" class="work-row" :data-booking="row.a.id">
            <span class="row-copy">
              <strong>{{row.student.name}} · {{row.task?.description||row.guide.typeName}}</strong>
              <small>{{row.s.date===today?'今天':row.s.date}}　{{row.s.start}}–{{row.s.end}}</small>
            </span>
            <StatusTag :value="row.label"/>
            <button class="btn btn-small btn-soft" @click="openBooking(row)">{{row.stage==='ready'?(row.label==='待汇总'?'去审核':'去录入'):row.stage==='submitted'?'查看进度':row.stage==='pending'?'去确认':'去核验'}}</button>
          </article>
          <p v-if="!bookings.length" class="no-items"><UiIcon name="calendar"/>{{phase==='today'?'今天暂无待处理的体检':'暂无待确认的预约'}}</p>
        </section>
      </div>
      <aside class="work-stack">
        <DoctorAttendance compact/>
        <AppointmentNotices/>
        <section class="panel work-list shift-list">
          <header>
            <h2>近期体检排班</h2>
            <button v-if="schedules.length>4" class="more" :aria-expanded="expanded" @click="expanded=!expanded">
              {{expanded?'收起':'全部 '+schedules.length+' 场'}}<UiIcon name="down" :size="14"/>
            </button>
          </header>
          <div class="shift-items">
            <div v-for="s in shifts" :key="s.id" class="work-row">
              <time :datetime="s.date">{{s.date===today?'今天':s.date.slice(5)}}<b>{{s.start}}–{{s.end}}</b></time>
              <span class="row-copy">
                <strong>{{s.team?.name||typeName(s.typeId)}}</strong>
                <small>{{s.checkinLocation||'报到地点待确认'}}</small>
              </span>
            </div>
          </div>
          <p v-if="!shifts.length" class="no-items">暂无后续开放排班</p>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.doctor-overview {--space:18px;--ink:#183352;--muted:#607693;display:grid;gap:var(--space);color:var(--ink);min-width:0;grid-template-columns:minmax(0,1fr)}
.work-heading,.work-heading time,.work-list header,.view-switch,.more,.work-row,.visit-link,.no-items,.work-queue span {display:flex;align-items:center}
.work-heading {gap:16px}
.work-heading h1 {font-size:25px;line-height:1.4}
.work-heading span,.work-heading time {color:var(--muted);font-size:13px}
.work-heading span {border-left:1px solid #d4dfef;padding-left:16px}
.work-heading time {margin-left:auto;gap:8px}
.work-queue {display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:12px}
.work-queue button {background:white;border:1px solid #e1e9f4;border-radius:12px;display:grid;grid-template-columns:1fr auto;align-items:center;gap:10px;
  text-align:left;padding:16px 18px;color:var(--ink);font-variant-numeric:tabular-nums}
.work-queue span {grid-column:1/-1;font-size:14px;color:#435b79;font-weight:500;gap:8px}
.work-queue span svg {color:#306ad2}
.work-queue button>svg {color:#879bb6}
.work-queue strong {font-size:30px;line-height:1.1}
.work-queue button:first-child {background:#2863d9;border-color:#2863d9;color:white}
.work-queue button:first-child :is(span,svg) {color:white}
.work-queue [data-task="pending"] span svg {color:#b66a0b}
.work-queue [data-task="today"] span svg,.work-queue [data-task="results"] span svg {color:#00887e}
.work-queue [data-task="review"] span svg {color:#7359be}
.work-columns {display:grid;grid-template-columns:minmax(0,1.65fr) minmax(330px,1fr);gap:var(--space);align-items:start}
.work-stack {display:grid;grid-template-columns:minmax(0,1fr);gap:var(--space);min-width:0}
.work-stack :deep(.exam-news) {margin:0}
.work-stack :deep(.news-item) {display:grid;grid-template-columns:minmax(0,1fr) 16px;gap:3px;font-size:13px}
.work-stack :deep(.news-item svg) {grid-column:2;grid-row:1/3}
.work-list {padding:0 22px}
.work-list header {min-height:65px;gap:16px;border-bottom:1px solid #e8eef7}
.work-list h2 {font-size:17px;color:var(--ink);margin:0}
.more[aria-expanded=true] svg {transform:rotate(180deg)}
.more {gap:3px;margin-left:auto;color:#235cbe;font-size:13px;min-height:36px}
.view-switch {gap:2px;background:#f2f5fa;border-radius:8px;padding:3px}
.view-switch button {color:#506783;border-radius:6px;padding:6px 12px;font-size:13px;line-height:1.4}
.view-switch button[aria-pressed=true] {background:white;color:#1d5acb;box-shadow:0 1px 4px #15396918;font-weight:600}
.work-row,.visit-link {gap:14px;min-width:0}
.work-row {min-height:80px;padding:14px 0}
.work-row+.work-row {border-top:1px solid #eff3f9}
.work-row .btn {flex-shrink:0}
.visit-link {flex:1;text-align:left}
.person {display:grid;place-items:center;width:40px;height:40px;border-radius:50%;flex-shrink:0;background:#e8f0ff;color:#255ebe;font-size:16px;font-weight:600}
.row-copy {min-width:0;flex:1;display:grid;gap:5px;line-height:1.5}
.row-copy strong {white-space:nowrap;text-overflow:ellipsis;overflow:hidden;font-size:15px;font-weight:600;color:var(--ink)}
.row-copy small {font-size:13px;color:var(--muted);overflow-wrap:anywhere}
.no-items {justify-content:center;gap:8px;color:var(--muted);font-size:14px;min-height:100px;margin:0}
.shift-items {max-height:380px;overflow-y:auto}
.shift-list time {font-size:13px;color:#3164bd;line-height:1.6;border-right:1px solid #e1e9f4;padding-right:14px;flex-shrink:0}
.shift-list time b {display:block;color:var(--ink);font-weight:600;font-variant-numeric:tabular-nums}
.shift-list .row-copy strong {font-size:14px;white-space:normal;overflow-wrap:anywhere}
.shift-list .row-copy small {font-size:12px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.doctor-overview button:focus-visible {outline:3px solid #74a1f8;outline-offset:2px}
@media(hover:hover) {
  .work-queue button:hover {border-color:#83a9f1;box-shadow:0 3px 10px #1e60c012}
  .work-queue button:first-child:hover {background:#1c54c2}
  .more:hover,.visit-link:hover strong {color:#125ce9;text-decoration:underline}
}
@media(max-width:1220px) {
  .doctor-overview {--space:14px}
  .work-queue button {padding:14px 12px}
  .work-queue {gap:9px}
  .work-list {padding:0 16px}
  .work-row,.visit-link,.work-list header {gap:10px}
}
@media(max-width:1090px) {
  .work-queue {grid-template-columns:repeat(3,minmax(0,1fr))}
  .work-queue button {grid-template-columns:1fr auto;padding:12px 14px}
  .work-queue span {grid-column:auto}
  .work-queue strong {font-size:24px}
  .work-queue button>svg {display:none}
}
@media(max-width:985px) {
  .work-columns {grid-template-columns:minmax(0,1fr)}
  .work-stack {display:contents}
  .booking-queue {order:3}
  .shift-list {order:4}
}
@media(max-width:760px) {
  .doctor-overview {--space:12px}
  .work-heading {display:none}
  .work-queue {gap:8px}
  .work-queue button {display:flex;align-items:start;flex-direction:column;gap:7px;padding:11px 12px}
  .work-queue span {font-size:13px;gap:5px}
  .work-queue span svg {width:15px}
  .work-queue strong {font-size:23px}
  .work-list {padding:0 14px}
  .work-list header {min-height:60px;gap:8px}
  .work-list h2 {font-size:16px}
  .view-switch button {padding:8px;font-size:12px}
  .more {min-height:44px;font-size:12px;gap:1px}
  .work-row {min-height:72px;padding:11px 0}
  .row-copy strong {font-size:14px}
  .row-copy small {font-size:12px}
  .work-row .btn {min-height:42px;padding:6px 10px}
  .person {width:32px;height:32px;font-size:14px}
}
@media(max-width:385px) {
  .work-queue button {padding:10px}
  .work-queue span svg,.person,.more svg {display:none}
  .work-list {padding:0 10px}
  .work-list h2 {font-size:15px}
  .work-list header,.work-row {gap:6px}
  .view-switch button {padding:9px 6px}
  .work-row .btn {padding:6px 8px}
}
</style>
