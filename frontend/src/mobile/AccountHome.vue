<script setup>
import { computed } from 'vue'
import { confirmAction, currentUser, hospitalName, logout, navigate, role, roleNames, state } from '../store'
import DoctorAvailability from '../components/DoctorAvailability.vue'
import UiIcon from '../components/UiIcon.vue'

defineEmits(['password','help'])
const isDoctor = computed(() => role.value === 'doctor')
const organization = computed(() => isDoctor.value
  ? hospitalName(currentUser.value.hospitalId)
  : state.profile.className)
const shift = computed(() => state.doctorAttendance?.current)
const dutyLabel = computed(() => {
  if (shift.value) return '在岗至 ' + shift.value.expectedEndAt.slice(11,16)
  const last = state.doctorAttendance?.history?.[0]
  return last?.checkedOutAt?.startsWith(state.serverDate) ? '今日已签退' : '未签到'
})
const shortcuts = computed(() => isDoctor.value ? [
  { page:'attendance', title:'签到与签退', icon:'clock', note:dutyLabel.value },
  { page:'records', title:'授权健康档案', icon:'folder' }
] : [
  { page:'profile', title:'个人资料', icon:'user', note:'健康背景与自我记录' },
  { page:'appointments', title:'我的预约', icon:'calendar', query:{view:'mine'} },
  { page:'surveys', title:'我的问卷回答', icon:'clipboard', query:{view:'mine'} }
])

function requestLogout(){
  confirmAction('退出登录', '退出后需要重新登录，未发送的问诊草稿会清空。', logout, '确认退出')
}
</script>

<template>
  <div class="account-home" :class="{clinician:isDoctor}">
    <header class="identity">
      <span class="portrait" aria-hidden="true">{{currentUser.name.slice(0,1)}}</span>
      <div class="identity-copy">
        <h1>{{currentUser.name}}</h1>
        <p>{{roleNames[role]}}<span v-if="organization">{{organization}}</span></p>
      </div>
      <svg viewBox="0 0 128 52" aria-hidden="true" class="rhythm">
        <path d="M2 30h32l7-10 8 10h12L72 4l13 44 9-25 6 7h26" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>
    </header>
    <section :aria-label="isDoctor?'我的工作':'我的健康服务'" class="account-group">
      <div v-if="isDoctor" class="item online-setting">
        <UiIcon name="chat"/>
        <div>
          <strong>在线接诊</strong>
          <p>{{currentUser.mustChangePassword?'修改初始密码后可开启':state.doctorPresence?.available===false?'暂时离开，线下签到不变':'可在线回复学生问诊'}}</p>
        </div>
        <DoctorAvailability v-if="!currentUser.mustChangePassword" as-switch/>
      </div>
      <button v-for="item in shortcuts" :key="item.page" type="button" class="item" @click="navigate(item.page,item.query)">
        <UiIcon :name="item.icon"/><strong>{{item.title}}</strong>
        <small v-if="item.note">{{item.note}}</small>
        <UiIcon class="more" name="chevron" :size="16"/>
      </button>
    </section>
    <section aria-label="账号与帮助" class="account-group">
      <button type="button" class="item" @click="$emit('password')">
        <UiIcon name="key"/><strong>修改密码</strong><UiIcon class="more" name="chevron" :size="16"/>
      </button>
      <button type="button" class="item" @click="$emit('help')">
        <UiIcon name="info"/><strong>使用帮助</strong><UiIcon class="more" name="chevron" :size="16"/>
      </button>
    </section>
    <button type="button" class="sign-out" @click="requestLogout">退出登录</button>
  </div>
</template>

<style scoped>
.account-home{--accent:#275fc8;--soft:#e2edff;display:grid;gap:16px;max-width:620px;margin:auto;color:#172f50}
.account-home.clinician{--accent:#08786e;--soft:#d9f3ef}
.identity{position:relative;isolation:isolate;overflow:hidden;display:flex;align-items:center;gap:15px;padding:24px 20px;border-radius:19px;background:linear-gradient(108deg,#fff 4%,var(--soft))}
.portrait{display:grid;place-items:center;flex:none;width:60px;height:60px;border:3px solid white;background:var(--accent);border-radius:50%;color:white;font-size:25px;font-weight:600;box-shadow:0 3px 10px #1e365419}
.identity-copy{min-width:0;overflow-wrap:anywhere}
.identity h1{font-size:21px;line-height:1.35;margin:0;color:#162e4c}
.identity p{font-size:13px;line-height:1.6;margin:6px 0 0;color:#445e77}
.identity p span::before{content:" · ";white-space:pre}
.rhythm{position:absolute;z-index:-1;color:var(--accent);opacity:.12;width:35%;top:10px;right:-9px}
.account-group,.sign-out{border-radius:16px;background:white;border:1px solid #e3ebf4;overflow:hidden}
.item{display:flex;align-items:center;gap:12px;padding:13px 17px;width:100%;min-height:57px;text-align:left;color:inherit;background:white}
.item+.item{border-top:1px solid #eef2f7}
.item>svg{color:var(--accent);flex:none}
.item>strong,.online-setting>div{flex:1}
.item strong,.sign-out{font-size:16px;font-weight:500}
.item small,.online-setting p{font-size:13px;line-height:1.5;color:#60748c}
.online-setting p{margin:3px 0 0}
.item .more{color:#8ea1b9}
.sign-out{min-height:53px;color:#bd3743}
button:is(:hover,:active){background:#fafcff}
button:focus-visible{outline:2px solid var(--accent);outline-offset:-3px}
@media(max-width:360px){
 .identity{padding:20px 14px;gap:11px}
 .portrait{width:50px;height:50px;font-size:21px}
 .item{gap:9px;padding:12px 13px}
 .item small{font-size:12px}
}
</style>
