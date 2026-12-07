<script setup>
import {computed} from 'vue'
import {state,navigate} from '../store'
import UiIcon from './UiIcon.vue'
const props=defineProps({doctorId:String})
const doctor=computed(()=>state.doctorAvailability?.find(d=>d.id===props.doctorId))
</script>
<template><button v-if="doctor" type="button" class="doctor-visit-status" :class="{on:doctor.onDuty}" :aria-label="'查看'+doctor.name+'的接诊安排'" @click="navigate('doctors',{doctor:doctor.id})"><i></i><span>{{doctor.onDuty?'在岗至 '+doctor.visit.expectedEndAt.slice(11,16):doctor.status}}<small v-if="doctor.onDuty">{{doctor.visit.location}}</small></span><UiIcon name="chevron" :size="13"/></button></template>
