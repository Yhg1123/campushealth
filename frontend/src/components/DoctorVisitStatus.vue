<script setup>
// 【前端】【医生签到】展示医生当前能否接诊，供学生选择医生时参考。
import {computed} from 'vue'
import {state,navigate} from '../store'
import UiIcon from './UiIcon.vue'
const props=defineProps({doctorId:String,compact:Boolean})
const doctor=computed(()=>state.doctorAvailability?.find(d=>d.id===props.doctorId))
</script>
<template>
 <button v-if="doctor" type="button" class="doctor-visit-status" :class="{on:doctor.onDuty}"
     :title="doctor.onDuty ? doctor.visit.location : doctor.status+' · 查看接诊安排'"
     :aria-label="'查看'+doctor.name+'的接诊安排'" @click="navigate('doctors',{doctor:doctor.id})">
  <i></i>
  <span>{{doctor.onDuty?'在岗至 '+doctor.visit.expectedEndAt.slice(11,16):compact?'接诊安排':doctor.status}}<small v-if="doctor.onDuty&&!compact">{{doctor.visit.location}}</small></span>
  <UiIcon name="chevron" :size="13"/>
 </button>
</template>
