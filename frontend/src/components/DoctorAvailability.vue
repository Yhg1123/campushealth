<script setup>
// 【前端】【医生签到】医生从侧栏开始接诊、暂时离开或恢复在线，保留当前班次安排。
import {ref} from 'vue'
import {heartbeatDoctor,notify} from '../store'
import {currentShift,offDutyLabel,receivingOnline as available,editAttendance} from '../doctor-attendance'
import UiIcon from './UiIcon.vue'
defineProps({asSwitch:Boolean,compact:Boolean})
const busy=ref(false)
async function toggle(){busy.value=true;try{await heartbeatDoctor(!available.value)}catch(e){notify(e.message)}finally{busy.value=false}}
</script>
<template>
  <button v-if="!currentShift" type="button" class="checkin-link" :class="{'doctor-availability':!asSwitch,compact}"
    aria-label="去签到" :title="offDutyLabel+'，点击签到并开始接诊'" @click="editAttendance">
    <UiIcon v-if="compact" name="clock" :size="18"/>
    <template v-else>
      <span v-if="!asSwitch">{{offDutyLabel}}</span>
      <strong>去签到<UiIcon name="chevron" :size="14"/></strong>
    </template>
  </button>
  <button v-else-if="asSwitch" type="button" class="presence-switch" role="switch" aria-label="在线接诊" :aria-checked="available" :disabled="busy" @click="toggle">
    <span aria-hidden="true"></span>
  </button>
  <button v-else type="button" class="doctor-availability" :class="{away:!available,compact}" :aria-pressed="available"
    :aria-label="available?'切换为暂时离开':'恢复在线接诊'"
    :title="available?'暂停线上回复，保留在岗安排':'暂时离开，点击恢复在线接诊'" :disabled="busy" @click="toggle">
    <UiIcon v-if="compact" name="chat" :size="18"/>
    <span v-else class="presence-label">{{available?'在线接诊':'暂时离开'}}</span>
    <span v-if="compact" class="presence-dot"></span>
    <span v-else class="track" aria-hidden="true"></span>
  </button>
</template>

<style scoped>
.checkin-link{display:flex;align-items:center;justify-content:space-between;min-height:40px;white-space:nowrap}
.checkin-link.doctor-availability{background:#f5f8fe;border-color:#dce6f8;color:#4a6082}
.checkin-link strong{display:flex;align-items:center;gap:3px;color:#245ac9;font-size:14px;font-weight:500}
.checkin-link:focus-visible{outline:2px solid #3972d5;outline-offset:2px}
.doctor-availability {justify-content:space-between;padding:6px 10px;min-height:36px;font-size:13px}
.doctor-availability.compact {justify-content:center;gap:5px;padding:6px 0;min-height:40px}
.track {width:30px;height:18px;border-radius:12px;background:#168574;padding:3px}
.track::before {content:'';display:block;width:12px;height:12px;border-radius:50%;background:white;transform:translateX(12px)}
.away .track {background:#8493a8}
.away .track::before {transform:none}
.presence-switch{display:grid;place-items:center;min-height:46px;min-width:50px;padding:0}
.presence-switch span{width:46px;height:27px;border-radius:16px;padding:3px;background:#94a5b8}
.presence-switch span::after{content:"";display:block;width:21px;height:21px;border-radius:50%;background:white;box-shadow:0 1px 4px #23344830}
.presence-switch[aria-checked=true] span{background:#10877a}
.presence-switch[aria-checked=true] span::after{transform:translateX(19px)}
.presence-switch:disabled{opacity:.65}
@media(prefers-reduced-motion:no-preference){.presence-switch span::after{transition:transform .16s}}
</style>
