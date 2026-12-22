<script setup>
// 【前端】【体检预约】用时间线展示预约、改期、到场及完成状态。
import {computed} from 'vue'
import {appointmentSteps} from '../appointment-utils.mjs'
import {navigate,state} from '../store'
import UiIcon from './UiIcon.vue'

const props=defineProps({appointment:{type:Object,required:true}})
const steps=computed(()=>appointmentSteps(props.appointment))
const related=computed(()=>state.appointments.filter(a=>
  a.id===props.appointment.previousAppointmentId || a.previousAppointmentId===props.appointment.id))
const captions={done:'时间未记录',closed:'时间未记录',next:'待处理',optional:'现场可直接核验',waiting:'待完成'}
</script>

<template>
  <section class="booking-progress" aria-label="预约进度">
    <h3>预约进度</h3>
    <ol>
      <li v-for="step in steps" :key="step.label" :class="step.state" :aria-current="step.state==='next'?'step':undefined">
        <span class="dot"><UiIcon v-if="step.state==='done'" name="check" :size="12"/></span>
        <strong>{{step.label}}</strong>
        <span>{{step.at||captions[step.state]}}</span>
      </li>
    </ol>
    <div v-if="related.length" class="linked">
      <button v-for="a in related" :key="a.id" type="button" class="link-button"
        @click="navigate('appointments',{appointment:a.id})">
        {{a.id===appointment.previousAppointmentId?'查看原预约':'查看改期后预约'}} · {{a.appointmentNumber}}
        <UiIcon name="arrow" :size="14"/>
      </button>
    </div>
  </section>
</template>

<style scoped>
.booking-progress {padding:18px 24px;border-bottom:1px solid #e4ecf6;container-type:inline-size}
h3 {margin:0 0 14px;font-size:15px;color:#243d61}
ol {list-style:none;display:flex;margin:0;padding:0}
li {position:relative;display:flex;flex:1;flex-direction:column;align-items:center;gap:4px;color:#687d98;font-size:12px;text-align:center;line-height:1.55}
li:not(:first-child)::before {content:"";position:absolute;top:8px;right:50%;width:100%;height:2px;background:#dfe7f3}
.dot {border:2px solid #c6d3e6;width:17px;height:17px;color:white;border-radius:50%;background:white;display:grid;place-items:center;z-index:1;box-shadow:0 0 0 4px white}
strong {font-size:13px;font-weight:600}
.done strong {color:#1b765e}
.done .dot,.done:not(:first-child)::before {background:#158268;border-color:#158268}
.next {color:#205dcb}
.next .dot {border:5px solid #316ef1}
.closed {color:#98570b}
.closed .dot {border:5px solid #d58a27}
.linked {margin-top:12px;display:flex;gap:8px 16px;flex-wrap:wrap}
.linked button {display:inline-flex;align-items:center;gap:4px;font-size:13px;overflow-wrap:anywhere}
@container (max-width:580px) {
  ol {display:grid;gap:0}
  li {display:grid;grid-template-columns:17px auto 1fr;gap:9px;min-height:36px;text-align:left}
  li span:last-child {text-align:right}
  li:not(:first-child)::before {width:2px;left:8px;height:100%;top:-50%}
}
@media(max-width:480px){.booking-progress{padding:14px}}
</style>
