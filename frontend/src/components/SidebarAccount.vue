<script setup>
// 【前端】【账号权限】侧栏展示当前用户，提供个人账号相关操作。
import UiIcon from './UiIcon.vue'
import DoctorAvailability from './DoctorAvailability.vue'
import { currentUser, role, roleNames } from '../store'

defineProps({compact:Boolean})
const emit=defineEmits(['help','password','logout','backup'])
const actions=[
  ['help','info','使用帮助'],
  ['password','key','修改密码'],
  ['logout','logout','退出登录']
]
</script>

<template>
  <section class="sidebar-account" :class="{compact}" aria-label="我的账号">
    <button v-if="role==='admin'" class="backup" type="button" aria-label="数据与备份"
      :title="compact?'数据与备份':undefined" @click="emit('backup')">
      <UiIcon name="folder" :size="18"/>
      <span v-if="!compact">数据与备份</span>
    </button>
    <div class="person" :title="currentUser.name+' · '+roleNames[role]">
      <span class="initial" :class="role" aria-hidden="true">{{currentUser.name.slice(0,1)}}</span>
      <div v-if="!compact" class="identity">
        <strong>{{currentUser.name}}</strong>
        <span>{{roleNames[role]}}</span>
      </div>
    </div>
    <DoctorAvailability v-if="role==='doctor'&&!currentUser.mustChangePassword" :compact="compact"/>
    <div class="tools">
      <button v-for="[action,icon,label] in actions" :key="action" :class="action" type="button"
        :aria-label="label" :title="compact?label:undefined" @click="emit(action)">
        <UiIcon :name="icon" :size="18"/>
        <span v-if="!compact">{{label}}</span>
      </button>
    </div>
  </section>
</template>

<style scoped>
.sidebar-account {
  flex:none;
  margin-top:auto;
  padding:12px 12px max(12px,env(safe-area-inset-bottom));
  border-top:1px solid #e7edf5;
  display:grid;
  gap:9px;
  color:#506580;
}
.person,.backup {display:flex;align-items:center;gap:10px;padding:3px 8px;min-width:0}
.initial {flex:none;display:grid;place-items:center;width:36px;height:36px;border-radius:50%;color:#285fc0;background:#eaf2ff;font-weight:600;font-size:16px}
.initial.doctor {color:#08786e;background:#e0f5ef}
.initial.admin {color:#6552ae;background:#f0ecfc}
.identity {display:grid;min-width:0;line-height:1.5}
.identity strong {color:#213755;font-size:14px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.identity span {color:#65778d;font-size:12px}
.tools {display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:2px}
.tools button,.backup {color:inherit;border-radius:8px}
.tools button {display:flex;flex-direction:column;align-items:center;justify-content:center;gap:5px;min-height:55px;padding:4px 0;font-size:12px;line-height:1.4;white-space:nowrap}
.backup {font-size:13px;min-height:40px;background:#f5f8fc}
.tools button:is(:hover,:focus-visible),.backup:is(:hover,:focus-visible) {color:#245ec9;background:#eff5ff}
.tools .logout:is(:hover,:focus-visible) {color:#b63843;background:#fff2f2}
button:focus-visible {outline:2px solid #6798ed;outline-offset:-2px}
.compact {gap:6px;padding-inline:12px}
.compact :is(.person,.backup) {justify-content:center;padding:0}
.compact .tools {grid-template-columns:1fr}
.compact .tools button {min-height:40px}
@media(max-height:650px) {
  .sidebar-account {gap:5px;padding-block:8px}
  .compact .person {display:none}
  .compact .tools button {min-height:36px}
}
</style>
