<script setup>
import {computed, ref} from 'vue'
import {state,heartbeatDoctor,notify} from '../store'
import UiIcon from './UiIcon.vue'
defineProps({asSwitch:Boolean})
const busy=ref(false),available=computed(()=>state.doctorPresence?.available!==false)
async function toggle(){busy.value=true;try{await heartbeatDoctor(!available.value)}catch(e){notify(e.message)}finally{busy.value=false}}
</script>
<template>
  <button v-if="asSwitch" type="button" class="presence-switch" role="switch" aria-label="在线接诊" :aria-checked="available" :disabled="busy" @click="toggle">
    <span aria-hidden="true"></span>
  </button>
  <button v-else class="doctor-availability" :class="{away:!available}" :aria-pressed="available" :aria-label="available?'切换为暂时离开':'恢复在线接诊'" :title="available?'点击切换为暂时离开':'点击恢复在线接诊'" :disabled="busy" @click="toggle"><span class="presence-dot"></span><span class="presence-label">{{available?'在线接诊':'暂时离开'}}</span><UiIcon name="down" :size="12"/></button>
</template>

<style scoped>
.presence-switch{display:grid;place-items:center;min-height:46px;min-width:50px;padding:0}
.presence-switch span{width:46px;height:27px;border-radius:16px;padding:3px;background:#94a5b8}
.presence-switch span::after{content:"";display:block;width:21px;height:21px;border-radius:50%;background:white;box-shadow:0 1px 4px #23344830}
.presence-switch[aria-checked=true] span{background:#10877a}
.presence-switch[aria-checked=true] span::after{transform:translateX(19px)}
.presence-switch:disabled{opacity:.65}
@media(prefers-reduced-motion:no-preference){.presence-switch span::after{transition:transform .16s}}
</style>
