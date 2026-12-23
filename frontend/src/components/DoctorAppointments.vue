<script setup>
// 【前端】【体检预约】医生查看预约并作出确认或拒绝决定。
import {computed,ref} from 'vue'
import {state,routeQuery,navigate,replacePageQuery,appointmentAction,confirmAppointmentApi,confirmAction,openForm} from '../store'
import {useDoctorAppointments} from '../use-doctor-appointments'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import CheckupGuide from './CheckupGuide.vue'

const query=ref('')
const tabs=[['all','全部'],['pending','待确认'],['today','今日安排'],['awaiting','待体检'],['ready','待录入'],['未到检','未到检'],['已过期','已过期'],['history','历史']]
const phase=computed(()=>tabs.some(([key])=>key===routeQuery.value.phase)?routeQuery.value.phase:'all')
const {entries,matches,count}=useDoctorAppointments()
// 【前端】 【体检预约】医生按预约编号定位待确认、待核验和可录入的记录。
const selected=computed(()=>entries.value.find(row=>row.a.id===routeQuery.value.appointment))
const results=computed(()=>{
 const term=query.value.trim().toLowerCase()
 return entries.value.filter(row=>matches(row,phase.value)&&(!term||
  [row.student.name,row.student.number,row.a.appointmentNumber,row.guide.typeName,row.task?.description,row.s.date,row.s.start,row.s.end].join(' ').toLowerCase().includes(term)))
})
function show(key){replacePageQuery('appointments',key==='all'?{}:{phase:key})}
function describe({student,guide,s,a}){
 return [student.name,guide.typeName,s.date+' '+s.start+'–'+s.end,a.appointmentNumber].join(' · ')
}
// 弹窗固定打开时的版本，避免管理员或学生操作后误处理已变更的预约。
function decide(row,action){
 const a={...row.a},details=describe(row)
 if(action==='confirm')return confirmAction('确认体检预约',details,()=>confirmAppointmentApi(a),'确认预约')
 if(action==='arrive')return confirmAction('核验学生到场',details+'。请核对到场学生的身份和预约编号。',()=>appointmentAction(a,'arrive'),'确认到场')
 openForm({title:'拒绝预约',description:details+'。原因会通知学生，名额将释放。',
  fields:[{key:'reason',label:'拒绝原因',type:'textarea',required:true,wide:true}],
  submitText:'确认拒绝',onSubmit:v=>appointmentAction(a,'reject',v.reason)})
}
</script>
<template>
 <div class="clinic-inbox">
  <template v-if="routeQuery.appointment">
   <button class="btn btn-small" @click="show(phase)">返回预约列表</button>
   <p v-if="!selected" class="panel empty-state">未找到可查看的预约</p>
  </template>
  <section v-else class="panel controls">
   <nav aria-label="筛选体检预约">
    <button v-for="[key,label] in tabs" :key="key" :aria-pressed="phase===key" @click="show(key)">{{label}} <strong>{{count(key)}}</strong></button>
   </nav>
   <div class="search-input"><UiIcon name="search" :size="16"/><input v-model="query" aria-label="搜索我的体检预约" placeholder="搜索学生、预约编号、项目或日期"/></div>
  </section>
  <article v-for="row in (routeQuery.appointment?(selected?[selected]:[]):results)" :key="row.a.id" class="panel exam-row" :data-doctor-booking="row.a.id">
   <div class="identity">
    <header><h3>{{row.student.name}}</h3><StatusTag :value="row.label"/><span v-if="row.a.noticeAt" class="new">新消息</span></header>
    <p v-if="row.student.number">{{row.student.number}} · {{row.student.department}}</p>
    <p v-if="selected&&row.student.phone&&row.student.phone!=='未填写'">联系电话 {{row.student.phone}}</p>
   </div>
   <div class="exam-time">
    <strong>{{row.s.date}}　{{row.s.start}}–{{row.s.end}}</strong>
    <p>{{row.guide.typeName}} · {{row.guide.checkinLocation||row.guide.hospitalName}}</p>
    <p v-if="row.task">{{row.task.description}}</p>
    <p>预约编号 {{row.a.appointmentNumber}}</p>
   </div>
   <div class="operations">
    <button v-if="!selected" class="btn btn-small" @click="navigate('appointments',{appointment:row.a.id,phase})">预约详情</button>
    <template v-if="row.stage==='pending'&&!row.ended">
     <button class="btn btn-small btn-primary" @click="decide(row,'confirm')">确认预约</button>
     <button class="btn btn-small btn-danger" @click="decide(row,'reject')">拒绝预约</button>
    </template>
    <button v-if="row.canArrive" class="btn btn-small btn-primary" @click="decide(row,'arrive')">核验到场</button>
    <button v-if="row.stage==='ready'" class="btn btn-small btn-primary" @click="navigate('results',{appointment:row.a.id})">{{row.task?.action||(row.a.hasExamDraft?'继续录入':'录入结果')}}</button>
    <button v-if="['已确认','已完成'].includes(row.a.status)&&state.authorizedStudentIds.includes(row.a.studentId)" class="btn btn-small"
     @click="navigate('records',{student:row.a.studentId,source:row.a.status==='已完成'?row.a.id:''})">健康档案</button>
   </div>
  </article>
  <CheckupGuide v-if="selected" :appointment="selected.a"/>
  <p v-if="!routeQuery.appointment&&!results.length" class="panel empty-state">暂无符合条件的体检预约</p>
 </div>
</template>
<style scoped>
.exam-row,.clinic-inbox,.identity header,.operations,.controls nav{display:flex;align-items:center;gap:12px}
.controls nav button[aria-pressed=true]{background:#eaf2ff;color:#1555c4}
.clinic-inbox{flex-direction:column;align-items:stretch}
.clinic-inbox>button{align-self:flex-start}
.controls,.exam-row{padding:18px 22px}
.controls nav{flex-wrap:wrap;gap:5px;margin-bottom:14px}
.controls nav button{padding:10px 14px;color:#4c627d;border-radius:8px;min-height:42px;font-size:14px}
.search-input{max-width:560px}
.search-input input{height:42px;width:100%;background:#fbfdff;border:1px solid #d7e3f6;border-radius:9px;padding:0 12px 0 40px;font-size:14px;color:#1a3859}
.search-input input:focus{outline:2px solid #8eb6ff}
.exam-row{gap:18px;flex-wrap:wrap;line-height:1.55;color:#213b5d;overflow-wrap:anywhere}
.identity{flex:1 1 165px}
.identity header,.operations{flex-wrap:wrap;gap:8px}
.identity h3,.exam-time strong{font-size:16px}
.exam-row p{font-size:13px;color:#536c8b;margin-top:4px}
.new{color:#1c5ad0;font-size:12px}
.exam-time{flex:2 1 240px}
.operations{justify-content:flex-end;margin-left:auto}
@media(max-width:760px){
 .controls,.exam-row{padding:14px}
 .controls nav{display:grid;grid-template-columns:repeat(3,minmax(0,1fr))}
 .controls nav button{padding:7px 0;font-size:13px}
 .exam-row{gap:12px;display:grid;grid-template-columns:minmax(0,1fr)}
 .operations{margin:0;justify-content:flex-start}
 .operations .btn{min-height:42px;flex:1 0 auto}
}
</style>
