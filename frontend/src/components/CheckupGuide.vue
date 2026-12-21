<script setup>
import {computed} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import DoctorVisitStatus from './DoctorVisitStatus.vue'
import {state,scheduleFor,navigate,role,DEMO_DAY} from '../store'
import {checkupGuide} from '../checkup-guide.mjs'
import {appointmentWindow} from '../appointment-utils.mjs'
const props=defineProps({appointment:Object,schedule:Object,preview:Boolean})
const slot=computed(()=>props.schedule||scheduleFor(props.appointment?.scheduleId))
const guide=computed(()=>checkupGuide(state,slot.value,props.appointment))
const timing=computed(()=>appointmentWindow(props.appointment,guide.value,slot.value,state.serverDate||DEMO_DAY,state.serverTime||''))
const steps=computed(()=>(guide.value.serviceFlow||'提交预约并等待确认\n按预约地点报到\n按照现场指引完成检查\n在健康档案查看结果').split(/\r?\n/).map(s=>s.trim()).filter(Boolean))
const record=computed(()=>state.records.find(r=>r.sourceId===props.appointment?.id&&r.type==='体检结果'))
function viewResult(){navigate('records',{student:props.appointment.studentId,source:props.appointment.id})}
</script>
<template>
 <section class="panel checkup-guide" aria-label="体检服务指引">
  <div class="panel-head"><div><span class="guide-eyebrow">到场准备</span><h2>{{preview?'本次体检服务安排':role==='student'?'我的体检指引':'体检服务指引'}}</h2><p>{{appointment?'预约编号 '+appointment.appointmentNumber:'预约前先了解安排'}}<span v-if="appointment"> · {{appointment.guide?'预约时保存的服务说明':'按现行服务说明展示'}}</span></p></div><span v-if="appointment?.isSimulated" class="simulation-pill">案例资料</span><StatusTag v-if="appointment" :value="appointment.status"/><span v-else class="soft-icon"><UiIcon name="hospital"/></span></div>
  <div v-if="appointment" class="guide-status" :class="{cancelled:appointment.status==='已取消'}" role="status"><UiIcon :name="appointment.status==='已完成'?'check':'info'" :size="18"/><div><strong>{{timing.active&&timing.ended?'预约时段已过，实际完成情况待核对':appointment.status==='待确认'?'预约已提交，请等待管理员确认':appointment.status==='已确认'?'预约已确认，请按约定时间到场':appointment.status==='已完成'?'体检已完成，检查结果已归档':'本次预约已取消，无需按此安排到场'}}</strong><p v-if="timing.active&&timing.ended">当前仍保留原预约状态。请联系服务科室核对检查进度或结果，无需按过往时段再次到场。</p><p v-else-if="appointment.status==='待确认'">确认后再按预约安排前往，进度会同步更新。</p><p v-else-if="appointment.reason">{{appointment.reason}}</p><p v-else-if="appointment.status==='已确认'">携带身份凭证，先到报到地点核验预约信息。</p><p v-else-if="appointment.status==='已完成'">可在健康档案中查看本次检查摘要与测量结果。</p></div></div>
  <div v-if="role==='student'&&guide.doctorId" class="guide-doctor-visit"><DoctorVisitStatus :doctor-id="guide.doctorId"/><small>在岗信息实时更新，体检时间仍以本次预约为准。</small></div>
  <div class="guide-layout"><div class="guide-main"><h3>去哪检查</h3><strong class="guide-hospital">{{guide.hospitalName||'医院安排待补充'}}</strong><p class="guide-type">{{guide.typeName}} <span v-if="guide.duration">· 预计 {{guide.duration}} 分钟</span></p><dl class="guide-facts"><div><dt><UiIcon name="calendar" :size="16"/>预约时间</dt><dd>{{guide.date}}<strong>{{guide.start}}–{{guide.end}}</strong></dd></div><div><dt><UiIcon name="hospital" :size="16"/>报到地点</dt><dd>{{guide.checkinLocation||guide.address||'请联系科室确认报到地点'}}<small v-if="guide.checkinLocation&&guide.address">服务地址：{{guide.address}}</small></dd></div><div><dt><UiIcon name="user" :size="16"/>负责医生</dt><dd>{{guide.doctorName||'本院体检医生协作接待'}}<small>{{guide.doctorDepartment||'具体检查顺序以现场工作人员指引为准'}}</small></dd></div><div><dt><UiIcon name="info" :size="16"/>联系信息</dt><dd>{{guide.phone||'未登记联系电话'}}<small v-if="guide.hours">服务时间：{{guide.hours}}</small></dd></div></dl><div class="guide-preparation"><h3>检查前准备</h3><p>{{guide.preparation||'请提前向服务科室确认检查准备要求。'}}</p><p v-if="guide.notes" class="guide-extra">{{guide.notes}}</p></div><details v-if="guide.description" class="guide-description"><summary>本次检查包含哪些内容</summary><p>{{guide.description}}</p></details></div>
   <aside class="guide-process"><h3>这次体检怎么进行</h3><ol><li v-for="(step,i) in steps" :key="i" :class="{reached:appointment?.status==='已完成'}"><span>{{String(i+1).padStart(2,'0')}}</span><p>{{step}}</p></li></ol><p class="front-note">{{preview?'提交后先等待预约确认。':appointment?.status==='已完成'&&role==='student'?'查看报告后，如有疑问可带报告发起问诊。':'到场后的具体检查顺序由现场工作人员安排。'}}</p><button v-if="appointment?.status==='已完成'&&record&&role!=='admin'" class="btn btn-primary" @click="viewResult">查看本次体检结果<UiIcon name="arrow" :size="16"/></button><p v-else-if="appointment?.status==='已完成'&&!record" class="front-note">本次历史结果暂未关联档案，请联系管理员核对。</p></aside>
  </div>
 </section>
</template>
