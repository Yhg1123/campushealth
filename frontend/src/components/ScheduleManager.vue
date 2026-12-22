<script setup>
// 【前端】【体检排班】管理员筛选排班并进入新增或编辑流程，保存入口见 AdminPages。
import {computed,ref,watch} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import DataPager from './DataPager.vue'
import {state,routeQuery,navigate,hospitalName,typeName,userName,DEMO_DAY} from '../store'
defineEmits(['edit'])
import {openCampusSchedules,scheduleEnded,schedulePeriod} from '../booking-utils.mjs'
const phase=ref('upcoming'),period=ref('')
const ended=s=>scheduleEnded(s,state.serverDate||DEMO_DAY,state.serverTime)
const openIds=computed(()=>new Set(openCampusSchedules(state,state.serverDate||DEMO_DAY).map(s=>s.id)))
function matches(s){
 const query=search.value.trim().toLowerCase()
 return (!period.value||schedulePeriod(s.start)===period.value)&&(!query||
   [s.id,s.date,s.start,s.end,s.start+'–'+s.end,hospitalName(s.hospitalId),typeName(s.typeId),s.doctorId?userName(s.doctorId):'',s.team?.name,s.team?.members.map(m=>m.doctorName).join(' '),s.checkinLocation].join(' ').toLowerCase().includes(query))
}
const phaseFilter=s=>phase.value==='all'||(phase.value==='past'?ended(s):!ended(s))
const displayStatus=s=>ended(s)?'已结束':s.status
const search=ref(''),status=ref(''),date=ref(''),page=ref(1)
const rows=computed(()=>state.schedules.filter(s=>phaseFilter(s)&&matches(s)&&(!routeQuery.value.doctor||s.doctorId===routeQuery.value.doctor||s.team?.members.some(m=>m.doctorId===routeQuery.value.doctor))&&(!routeQuery.value.hospital||s.hospitalId===routeQuery.value.hospital)&&(!routeQuery.value.type||s.typeId===routeQuery.value.type)&&(!status.value||displayStatus(s)===status.value)&&(!date.value||s.date===date.value)).sort((a,b)=>(phase.value==='past'?b.date.localeCompare(a.date):a.date.localeCompare(b.date))||a.start.localeCompare(b.start)))
const future=computed(()=>rows.value.filter(s=>openIds.value.has(s.id)))
const quota=computed(()=>future.value.reduce((sum,s)=>sum+Math.max(0,s.capacity-s.reserved),0))
watch([search,status,date,routeQuery,phase,period],()=>page.value=1)
watch(date,()=>{if(date.value)phase.value='all'})
watch(status,()=>{if(status.value==='已结束')phase.value='past';else if(status.value&&phase.value==='past')phase.value='upcoming'})
watch(phase,()=>{if((phase.value==='upcoming'&&status.value==='已结束')||(phase.value==='past'&&status.value!=='已结束'))status.value=''})
function reset(){period.value='';phase.value='upcoming';search.value='';status.value='';date.value='';navigate('schedules')}
</script>
<template><div class="schedule-manager"><div class="service-metrics"><article class="panel"><span>当前筛选排班</span><strong>{{rows.length}}<small>个</small></strong></article><article class="panel"><span>开放的校内安排</span><strong>{{future.length}}<small>个</small></strong></article><article class="panel"><span>剩余可预约名额</span><strong>{{quota}}<small>个</small></strong></article></div><section class="panel"><div class="tabs"><button :class="{active:phase==='upcoming'}" @click="phase='upcoming'">即将到来</button><button :class="{active:phase==='past'}" @click="phase='past'">历史排班</button><button :class="{active:phase==='all'}" @click="phase='all'">全部排班</button></div><div class="filters"><label class="filter-field grow">科室 / 项目 / 医生<div class="search-input"><UiIcon name="search" :size="16"/><input v-model="search" aria-label="搜索排班" placeholder="输入科室、体检项目或医生"/></div></label><label class="filter-field">日期<input v-model="date" type="date" aria-label="筛选排班日期"/></label><label class="filter-field">时段<select v-model="period" aria-label="筛选排班时段"><option value="">全部时段</option><option value="morning">上午</option><option value="afternoon">下午</option><option value="evening">晚间</option></select></label><label class="filter-field">状态<select v-model="status" aria-label="排班状态"><option value="">全部状态</option><option>开放</option><option>关闭</option><option>已结束</option></select></label><button class="btn" @click="reset">重置</button></div><div v-if="routeQuery.doctor||routeQuery.hospital||routeQuery.type" class="schedule-filter-context">关联筛选：{{routeQuery.doctor?userName(routeQuery.doctor):routeQuery.hospital?hospitalName(routeQuery.hospital):typeName(routeQuery.type)}}<button class="link-button" @click="reset">查看全部排班</button></div></section>
 <div class="schedule-card-grid"><article v-for="s in rows.slice((page-1)*6,page*6)" :key="s.id" class="panel schedule-card" :data-admin-schedule="s.id"><div class="schedule-card-head"><div><span>{{hospitalName(s.hospitalId)}}</span><h2>{{typeName(s.typeId)}}</h2></div><StatusTag :value="displayStatus(s)"/></div><div class="schedule-card-time"><UiIcon name="calendar" :size="20"/><strong>{{s.date}}</strong><span>{{s.start}}–{{s.end}}</span></div><div class="schedule-card-facts"><div><span>{{s.team?s.team.name+' · '+s.team.members.length+' 人':'负责医生'}}</span><strong>{{s.doctorId?userName(s.doctorId):'院内协作（历史安排）'}}</strong></div><div><span>报到地点</span><strong>{{s.checkinLocation||state.hospitals.find(h=>h.id===s.hospitalId)?.address}}</strong></div></div><p v-if="state.hospitals.find(h=>h.id===s.hospitalId)?.kind==='external'" class="section-explanation">历史院外安排，仅保留追溯，不开放新的直接预约。</p><details v-if="s.team"><summary>查看组内分工</summary><p v-for="m in s.team.members" :key="m.doctorId">{{m.doctorName}}{{s.doctorId===m.doctorId?'（组长）':''}} · {{m.labels.join('、')}}</p></details><div class="schedule-capacity"><span>已占名额 <strong>{{s.reserved}}</strong> / {{s.capacity}}</span><span>可约 {{openIds.has(s.id)?Math.max(0,s.capacity-s.reserved):0}}</span></div><div class="schedule-capacity-track"><span :style="{width:(s.capacity?s.reserved/s.capacity*100:0)+'%'}"></span></div><div class="schedule-card-actions"><button class="btn btn-soft btn-small" @click="navigate('appointments',{schedule:s.id})">查看预约</button><button class="btn btn-small" @click="$emit('edit',s)">编辑排班</button></div></article></div><section v-if="!rows.length" class="panel empty-state"><UiIcon name="calendar" :size="34"/><h3>暂无符合条件的排班</h3><p>可以重置筛选，或新建校内服务安排。</p></section><section class="panel"><DataPager v-model:page="page" :total="rows.length"/></section></div></template>
