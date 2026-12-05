<script setup>
import {computed, ref} from 'vue'
import {state,heartbeatDoctor,notify} from '../store'
import UiIcon from './UiIcon.vue'
const busy=ref(false),available=computed(()=>state.doctorPresence?.available!==false)
async function toggle(){busy.value=true;try{await heartbeatDoctor(!available.value)}catch(e){notify(e.message)}finally{busy.value=false}}
</script>
<template><button class="doctor-availability" :class="{away:!available}" :aria-pressed="available" :aria-label="available?'切换为暂时离开':'恢复在线接诊'" :title="available?'点击切换为暂时离开':'点击恢复在线接诊'" :disabled="busy" @click="toggle"><span class="presence-dot"></span><span class="presence-label">{{available?'在线接诊':'暂时离开'}}</span><UiIcon name="down" :size="12"/></button></template>
