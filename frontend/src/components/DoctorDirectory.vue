<script setup>
// 【前端】【医生查询】按科室和医生查找服务，并进入预约或问诊流程。
import {computed,ref} from 'vue'
import UiIcon from './UiIcon.vue'
import {useDoctorFilters} from '../use-doctor-filters'
import {slotState,overlappingAppointment} from '../booking-utils.mjs'
import {doctorChoices} from '../mobile/health.mjs'
import {state,navigate,refreshWorkspace,notify} from '../store'
const props=defineProps({appointments:Array,schedules:Array,today:String})
const emit=defineEmits(['consult'])
const {hospital,search,onlyDuty,onlyBookable,focusId:selected,clear}=useDoctorFilters()
const busy=ref(false)
// 【前端】【找医生】电脑端读取在岗安排和可约时段，筛选后可跳转预约。
const doctors=computed(()=>state.doctorAvailability||[])
const visible=computed(()=>doctorChoices({
 doctors:doctors.value.filter(d=>!selected.value||selected.value===d.id),schedules:props.schedules,
 appointments:props.appointments,today:props.today,time:state.serverTime,
 hospital:hospital.value,search:search.value,onlyDuty:onlyDuty.value,onlyBookable:onlyBookable.value
}).map(({doctor,slots})=>({...doctor,schedules:onlyBookable.value?slots.slice(0,3).map(slot=>({
 ...slot,typeName:state.examTypes.find(t=>t.id===slot.typeId)?.name,remaining:slot.capacity-slot.reserved
})):doctor.schedules})))
const slotsById=computed(()=>new Map(props.schedules.map(slot=>[slot.id,slot])))
function slotStatus(summary){
 const slot=slotsById.value.get(summary.id)
 return slot?slotState(slot,props.appointments,props.today,state.serverTime):'closed'
}
function label(slot){
 return {completed:'已完成 · 查看',booked:'已预约 · 查看',conflict:'时间冲突 · 查看',ended:'已结束',full:'已满额',closed:'已关闭',available:'余 '+slot.remaining+' 位'}[slotStatus(slot)]
}
function book(d,slot){
 if(slot){
  const live=slotsById.value.get(slot.id)
  if(!live)return
  const existing=props.appointments.find(a=>a.scheduleId===slot.id)||overlappingAppointment(live,props.appointments)
  if(existing)return navigate('appointments',{appointment:existing.id})
  if(slotStatus(slot)!=='available')return
 }
 navigate('appointments',{doctor:d.id,hospital:d.hospitalId,...(slot?{schedule:slot.id}:{})})
}
async function refresh(){if(busy.value)return;busy.value=true;try{await refreshWorkspace();notify('医生接诊安排已刷新。')}catch(e){notify(e.message)}finally{busy.value=false}}
</script>
<template>
 <div class="doctor-directory">
 <section class="doctor-directory-intro panel">
 <div><span class="attendance-eyebrow">校医服务</span><h2>先看接诊时间，再安心前往</h2><p>在岗时间与地点由医生签到发布。体检仍请按已确认的预约时段到场。</p></div>
 <div class="directory-totals"><strong>{{doctors.filter(d=>d.onDuty).length}}<span>位医生在岗</span></strong>
 <button class="btn" :disabled="busy" @click="refresh"><UiIcon name="clock" :size="15"/>{{busy?'更新中…':'刷新安排'}}</button></div>
 </section><section class="panel directory-filters">
 <label class="filter-field">校内科室<select v-model="hospital" aria-label="筛选医生科室"><option value="">全部科室</option><option v-for="h in state.hospitals.filter(h=>h.enabled&&h.kind==='campus')" :key="h.id" :value="h.id">{{h.name}}</option></select></label>
 <label class="filter-field grow">医生 / 接诊地点<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="search" aria-label="搜索医生或接诊地点" placeholder="输入医生、科室或诊室"/></div></label>
 <label class="directory-duty-filter"><input v-model="onlyDuty" type="checkbox"/>只看在岗医生</label>
 <label class="directory-duty-filter"><input v-model="onlyBookable" type="checkbox"/>只看有余号</label>
 </section><button v-if="selected" class="btn btn-soft" style="margin-bottom:14px" @click="clear">查看全部医生</button>
 <div class="doctor-visit-grid">
 <article v-for="d in visible" :key="d.id" class="panel doctor-visit-card" :class="{highlighted:selected===d.id}" :data-doctor-visit="d.id">
 <header><span class="avatar doctor">{{d.name.slice(0,1)}}</span>
 <div><h2>{{d.name}}</h2><p>{{d.hospitalName}}</p><p v-if="d.externalHospitalName" style="overflow-wrap:anywhere">外聘 · {{d.externalHospitalName}}</p></div><span class="duty-badge" :class="{on:d.onDuty}"><i></i>{{d.status}}</span></header>
 <div class="doctor-visit-window" :class="{on:d.onDuty}"><UiIcon name="clock" :size="21"/>
 <div><strong>{{d.onDuty?'在岗接诊 · '+d.visit.expectedEndAt.slice(11,16)+' 结束':d.status==='已签退'?'今日接诊已签退':d.status==='时段已结束'?'本次接诊时段已结束':'暂未发布在岗时间'}}</strong><p>{{d.onDuty?'签到于 '+d.visit.checkedInAt.slice(11,16):'可查看下方已公布排班，或稍后刷新接诊状态。'}}</p></div></div>
 <div v-if="d.onDuty" class="doctor-visit-location"><UiIcon name="hospital" :size="17"/>
 <div><span>本次接诊地点</span><strong>{{d.visit.location}}</strong><p v-if="d.visit.note">{{d.visit.note}}</p></div></div>
 <div class="doctor-visit-schedules"><h3>已公布的后续排班<span>以预约确认结果为准</span></h3>
 <button v-for="s in d.schedules" :key="s.id" :disabled="['closed','ended','full'].includes(slotStatus(s))" @click="book(d,s)">
 <div><strong>{{s.date.slice(5)}}<small>{{s.start}}–{{s.end}}</small></strong><span>{{s.typeName}}{{slotsById.get(s.id)?.team?' · '+slotsById.get(s.id).team.name:''}}</span></div><span class="schedule-quota">{{label(s)}}<UiIcon name="chevron" :size="13"/></span></button><p v-if="!d.schedules.length" class="directory-no-schedule">暂无已公布排班，可通过健康问诊了解后续安排。</p></div>
 <footer>
 <button v-if="d.schedules.length" class="btn btn-soft btn-small" @click="book(d)">查看此医生排班<UiIcon name="arrow" :size="14"/></button>
 <button class="btn btn-small" @click="emit('consult')"><UiIcon name="chat" :size="14"/>普通问诊</button>
 </footer></article></div>
 <section v-if="!visible.length" class="panel empty-state"><UiIcon name="hospital" :size="32"/><h3>暂无符合条件的医生</h3><p>可调整科室、搜索条件或取消“只看在岗医生”。</p>
 <button class="btn" @click="clear">重置筛选</button>
 </section></div></template>

<style scoped>
.directory-filters{flex-wrap:wrap}
.doctor-visit-schedules button:disabled{cursor:default;color:#758399;opacity:.75}
</style>
