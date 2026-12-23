<script setup>
// 【前端】【医生签到】医生维护当班时间、接诊安排和签退状态。
import {computed} from 'vue'
import TableAction from './TableAction.vue'
import UiIcon from './UiIcon.vue'
import {state,currentUser,hospitalName,navigate,confirmAction,checkOutDoctor,refreshWorkspace,notify} from '../store'
import {currentShift as shift,editAttendance as edit} from '../doctor-attendance'
defineProps({compact:Boolean})
// 【前端】【签到与签退】展示当前班次及历史记录，签退时同步结束在线接诊。
const history=computed(()=>state.doctorAttendance?.history||[])
const today=computed(()=>state.serverDate||'')
const todays=computed(()=>history.value.filter(s=>s.checkedInAt.startsWith(today.value)))
function signOut(){const s=shift.value;if(s)confirmAction('确认签退',`本次接诊地点：${s.location}。签退后将同时关闭在线接诊，学生端不再显示你在岗。已确认预约仍会保留。`,()=>checkOutDoctor(s),'确认签退')}
async function refresh(){try{await refreshWorkspace();notify('接诊状态已刷新。')}catch(e){notify(e.message)}}
</script>
<template>
 <section v-if="compact" class="panel duty-summary" aria-label="线下接诊">
  <header>
   <h2>线下接诊</h2>
   <span class="duty-badge" :class="{on:shift}"><i></i>{{shift?'在岗接诊':'未签到'}}</span>
   <button class="history-link" @click="navigate('attendance')">签到记录<UiIcon name="chevron" :size="14"/></button>
  </header>
  <template v-if="shift">
   <strong><UiIcon name="clock" :size="17"/>{{shift.checkedInAt.slice(11,16)}} – {{shift.expectedEndAt.slice(11,16)}}</strong>
   <p :title="shift.location"><UiIcon name="hospital" :size="16"/><span>{{shift.location}}</span></p>
   <div class="duty-actions">
    <button class="btn btn-small btn-soft" @click="edit"><UiIcon name="edit" :size="15"/>更新安排</button>
    <button class="btn btn-small" @click="signOut">签退</button>
   </div>
  </template>
  <template v-else>
   <p>签到后自动开启在线接诊，学生可查看接诊地点和时间。</p>
   <button class="btn btn-primary btn-small" @click="edit"><UiIcon name="check" :size="16"/>签到并开始接诊</button>
  </template>
 </section>
 <section v-else class="panel attendance-panel" aria-label="医生签到与接诊安排">
  <header class="attendance-header"><div><span class="attendance-eyebrow">接诊安排</span><h2>我的签到与签退</h2><p>{{hospitalName(currentUser.hospitalId)}} · {{currentUser.name}}</p></div><span class="duty-badge" :class="{on:shift}"><i></i>{{shift?'在岗接诊':'未在接诊时段'}}</span></header>
  <div class="attendance-main"><div class="attendance-clock"><span class="soft-icon"><UiIcon name="clock" :size="25"/></span><div><strong>{{shift?shift.checkedInAt.slice(11,16)+' — '+shift.expectedEndAt.slice(11,16):'到岗后，发布接诊时间'}}</strong><p>{{shift?shift.location:'学生可据此了解什么时候、去哪里找你。'}}</p></div></div><p v-if="shift?.note" class="attendance-note">{{shift.note}}</p><div class="attendance-actions"><template v-if="shift"><button class="btn btn-soft" @click="edit"><UiIcon name="edit" :size="15"/>更新安排</button><button class="btn" @click="signOut"><UiIcon name="logout" :size="15"/>签退</button></template><button v-else class="btn btn-primary" @click="edit"><UiIcon name="check" :size="16"/>签到并开始接诊</button><TableAction @click="refresh" tone="neutral">刷新状态</TableAction></div></div>
  <footer class="attendance-foot"><UiIcon name="info" :size="14"/><span>签到自动开启在线接诊，签退或时段结束后自动关闭。临时暂停线上回复不影响在岗安排。</span></footer>
 </section>
 <template v-if="!compact"><div class="attendance-summary"><article class="panel"><span>今日签到</span><strong>{{todays.length}}<small>次</small></strong></article><article class="panel"><span>最近签到</span><strong>{{history[0]?.checkedInAt.slice(11,16)||'—'}}</strong><small>{{history[0]?.checkedInAt.slice(0,10)||'暂无记录'}}</small></article><article class="panel"><span>当前接诊</span><strong>{{shift?'进行中':'已结束 / 未开始'}}</strong><small>{{shift?'预计 '+shift.expectedEndAt.slice(11,16)+' 结束':'到岗后可再次签到'}}</small></article></div><section class="panel attendance-history"><div class="panel-head"><div><h2>最近签到记录</h2><p>保留最近 30 次记录，时间由服务器记录</p></div><span class="table-count">{{history.length}} 条</span></div><div v-if="history.length" class="attendance-history-list"><article v-for="s in history" :key="s.id" :data-attendance-id="s.id"><span class="attendance-history-date">{{s.checkedInAt.slice(5,10)}}<small>{{s.checkedInAt.slice(0,4)}}</small></span><div><h3>{{s.location}}</h3><p>签到 {{s.checkedInAt.slice(11,16)}}<span>结束 {{s.checkedOutAt?s.checkedOutAt.slice(11,16):s.onDuty?'预计 '+s.expectedEndAt.slice(11,16):s.expectedEndAt.slice(11,16)}}</span></p><small v-if="s.note">{{s.note}}</small></div><span class="duty-badge" :class="{on:s.onDuty}">{{s.status}}</span></article></div><div v-else class="empty-state"><UiIcon name="clock" :size="32"/><h3>还没有签到记录</h3><p>首次签到后会在这里保留本次接诊安排。</p></div></section></template>
</template>
<style scoped>
.duty-summary {padding:18px 20px;display:grid;gap:12px}
.duty-summary :is(header,strong,p,button),.duty-actions {display:flex;align-items:center;gap:8px}
.duty-summary h2 {font-size:17px;line-height:1.5}
.history-link {margin-left:auto;font-size:13px;color:#285fc6;min-height:32px}
.duty-summary strong {font-size:18px;font-variant-numeric:tabular-nums}
.duty-summary p {font-size:13px;color:#516886;line-height:1.7;margin:0}
.duty-summary p span {display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2;overflow:hidden;overflow-wrap:anywhere}
.duty-summary svg {flex-shrink:0}
.duty-summary :is(strong,p) svg {color:#6486bc}
.duty-actions button {flex:1}
@media(max-width:760px) {
 .duty-summary {padding:10px 15px 15px;gap:8px}
 .duty-summary button {min-height:44px}
 .duty-summary h2 {font-size:16px}
}
</style>
