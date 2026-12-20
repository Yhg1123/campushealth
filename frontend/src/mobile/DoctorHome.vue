<script setup>
import {computed} from 'vue'
import DoctorAttendance from '../components/DoctorAttendance.vue'
import UiIcon from '../components/UiIcon.vue'
import {state,typeName,navigate} from '../store'
const props=defineProps({waiting:Number,active:Number,pending:Number,exams:Number,schedules:Array})
defineEmits(['queue','task'])
const shifts=computed(()=>props.schedules.filter(s=>s.date>state.serverDate||s.end>state.serverTime)
  .sort((a,b)=>a.date.localeCompare(b.date)||a.start.localeCompare(b.start)).slice(0,4))
</script>

<template>
 <div class="doctor-today">
  <DoctorAttendance compact/>
  <section class="work-queue" aria-label="待办工作">
   <button @click="$emit('queue','待接诊')"><UiIcon name="chat"/>待接诊 <strong>{{waiting}}</strong></button>
   <button @click="$emit('queue','进行中')"><UiIcon name="users"/>我在跟进 <strong>{{active}}</strong></button>
   <button @click="$emit('task','review')"><UiIcon name="clipboard"/>待审核 <strong>{{pending}}</strong></button>
   <button @click="$emit('task','results')"><UiIcon name="pulse"/>待录入 <strong>{{exams}}</strong></button>
  </section>
  <section class="panel shift-list">
   <header><h2>近期体检排班</h2><button @click="navigate('records')">授权档案<UiIcon name="chevron" :size="15"/></button></header>
   <div v-for="s in shifts" :key="s.id">
    <time>{{s.date===state.serverDate?'今天':s.date.slice(5)}}<b>{{s.start.slice(0,5)}}–{{s.end.slice(0,5)}}</b></time>
    <span>{{typeName(s.typeId)}}<small>{{s.checkinLocation||'报到地点待确认'}}</small></span>
   </div>
   <p v-if="!shifts.length">暂无后续开放排班</p>
  </section>
 </div>
</template>
<style scoped>
.doctor-today {display:grid;grid-template-columns:minmax(0,1fr);gap:14px}
.doctor-today :deep(.attendance-panel) {margin:0}
.work-queue {display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
.work-queue button {display:flex;align-items:center;gap:6px;background:#fff;color:#254669;font-size:13px;padding:15px 11px;border-radius:14px}
.work-queue svg {color:#148a84;width:18px}
.work-queue strong {margin-left:auto;font-size:21px}
.shift-list {padding:10px 16px}
header,header button,.shift-list div {display:flex;align-items:center;justify-content:space-between}
h2 {font-size:16px}
header button {font-size:13px;color:#285ebb;min-height:44px}
.shift-list div {padding:13px 0;gap:15px;border-top:1px solid #ecf1f6;font-size:13px;text-align:right;overflow-wrap:anywhere}
time {flex:none;text-align:left;color:#165cc2}
b,small {display:block;margin-top:5px}
small,p {color:#607790;font-size:12px}
</style>
