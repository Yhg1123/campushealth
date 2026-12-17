<script setup>
import {computed,ref,watch} from 'vue'
import {dateLabel,remaining} from '../booking-utils.mjs'
import {doctorChoices,bookingQuery} from './health.mjs'
import {state,navigate,routeQuery,refreshWorkspace,notify,typeName} from '../store'
import UiIcon from '../components/UiIcon.vue'

const props=defineProps({schedules:Array,appointments:Array,today:String})
const emit=defineEmits(['consult'])
const hospital=ref(''),search=ref(''),onlyDuty=ref(routeQuery.value.duty==='1'),onlyBookable=ref(false),busy=ref(false)
const focusId=ref('')
watch(()=>routeQuery.value.doctor,id=>{focusId.value=id||''},{immediate:true})
const doctors=computed(()=>doctorChoices({
  doctors:state.doctorAvailability.filter(d=>!focusId.value||focusId.value===d.id),schedules:props.schedules,appointments:props.appointments,
  today:props.today,time:state.serverTime,hospital:hospital.value,search:search.value,
  onlyDuty:onlyDuty.value,onlyBookable:onlyBookable.value
}))
function clear(){focusId.value='';hospital.value='';search.value='';onlyDuty.value=false;onlyBookable.value=false}
async function refresh(){
  busy.value=true
  try{await refreshWorkspace();notify('已更新接诊安排')}catch(e){notify(e.message)}finally{busy.value=false}
}
</script>

<template>
 <div class="finder">
  <button v-if="focusId" class="btn btn-soft" style="margin-bottom:12px" @click="navigate('doctors')">查看全部医生</button>
  <div class="finder-tools">
   <label><UiIcon name="search" :size="18"/><input v-model="search" type="search" placeholder="搜索医生、科室或地点" aria-label="搜索医生或接诊地点"/></label>
   <button aria-label="刷新安排" @click="refresh" :disabled="busy">{{busy?'更新中':'刷新'}}</button>
  </div>
  <div class="finder-filter">
   <select v-model="hospital" aria-label="筛选医生科室"><option value="">全部科室</option><option v-for="h in state.hospitals.filter(h=>h.enabled&&h.kind==='campus')" :key="h.id" :value="h.id">{{h.name}}</option></select>
   <button :aria-pressed="onlyDuty" @click="onlyDuty=!onlyDuty">在岗中</button>
   <button :aria-pressed="onlyBookable" @click="onlyBookable=!onlyBookable">有余号</button>
  </div>
  <p class="finder-hint">在岗表示医生已签到，体检请按确认的预约时段到场。</p>
  <article v-for="{doctor:d,slots} in doctors" :key="d.id" :data-doctor-visit="d.id">
   <header><span class="avatar doctor">{{d.name.slice(0,1)}}</span><div><h2>{{d.name}}</h2><p>{{d.hospitalName}}</p></div><span class="duty-badge" :class="{on:d.onDuty}"><i></i>{{d.status}}</span></header>
   <div v-if="d.onDuty" class="visit-now"><strong>{{d.visit.location}}</strong> · 至 {{d.visit.expectedEndAt.slice(11,16)}}<p v-if="d.visit.note">{{d.visit.note}}</p></div>
   <button v-for="s in slots.slice(0,2)" :key="s.id" :data-slot="s.id" class="next-slot" @click="navigate('appointments',bookingQuery(d,s))">
    <span><strong>{{s.date===today?'今天':dateLabel(s.date)}}　{{s.start.slice(0,5)}}–{{s.end.slice(0,5)}}</strong><small>{{typeName(s.typeId)}}</small></span>
    <b>余 {{remaining(s)}} 位</b><UiIcon name="chevron" :size="16"/>
   </button>
   <p v-if="!slots.length" class="no-slots">暂无可约时段，可查看其他医生的排班。</p>
   <footer>
    <button class="btn" @click="emit('consult',{subject:d.hospitalName+'检查咨询'})">普通问诊</button>
    <button v-if="slots.length" class="btn btn-primary" @click="navigate('appointments',bookingQuery(d))">查看全部排班</button>
    <button v-else class="btn btn-soft" @click="navigate('appointments',{hospital:d.hospitalId})">本科室排班</button>
   </footer>
  </article>
  <div v-if="!doctors.length" class="panel empty-state"><h3>暂无符合条件的医生</h3><button class="btn" @click="clear">清除筛选</button><button class="btn btn-primary" @click="navigate('appointments')">按日期找时段</button></div>
 </div>
</template>

<style scoped>
.finder {color:#1c385b;font-size:14px}
.finder-tools,.finder-filter,header,footer,.next-slot,.finder-tools label {display:flex;align-items:center;gap:10px}
.finder-tools>button {min-height:44px;color:#2562ce}
.finder-tools label {background:white;color:#607997;padding:0 12px;border-radius:13px;flex:1;min-width:0}
.finder-tools input {height:44px;font-size:16px;flex:1;min-width:0;border:none;background:transparent;padding:0}
.finder-filter {margin:11px 0 9px;gap:7px}
.finder-filter select,.finder-filter button {border:1px solid #dce5f1;border-radius:11px;color:#365371;background:white;min-height:42px;padding:0 11px;font-size:13px}
.finder-filter select {min-width:0;flex:1}
.finder-filter button[aria-pressed=true] {background:#2261d0;color:white;border-color:#2261d0}
.finder-hint {font-size:12px;line-height:1.75;color:#60748e;margin:0 2px}
article {margin-top:12px;padding:16px;background:white;border-radius:17px;box-shadow:0 3px 14px #20437609;overflow-wrap:anywhere}
header {margin-bottom:12px}
header>div,.next-slot span {flex:1;min-width:0}
h2 {font-size:16px;margin:0}
header p,.next-slot small,.no-slots {color:#617691;font-size:12px;margin:4px 0 0}
.visit-now {background:#eaf9f6;color:#127667;line-height:1.6;padding:11px;border-radius:10px;margin-bottom:9px;font-size:13px}
.next-slot {border-top:1px solid #eef2fa;text-align:left;padding:12px 0;width:100%;color:#223a5c;font-size:14px}
.next-slot small {display:block}
.next-slot b {font-size:12px;color:#067769}
.next-slot svg {color:#477bd9}
footer {margin-top:8px}
footer .btn {min-height:43px;flex:1;padding:6px;font-size:13px}
.empty-state {display:grid;gap:12px;margin-top:14px}
</style>
