<script setup>
// 【前端】【系统启动】登录后按角色挂载学生、医生或管理员页面，并承载全局表单与弹窗。
import { defineAsyncComponent, ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import UiIcon from './components/UiIcon.vue'
import PhraseTextarea from './components/PhraseTextarea.vue'
import ExamEntry from './components/ExamEntry.vue'
import ExamTeamEditor from './components/ExamTeamEditor.vue'
import ConsultationFacts from './components/ConsultationFacts.vue'
import LoginPage from './components/LoginPage.vue'
import AccountSecurity from './components/AccountSecurity.vue'
import ServiceHelp from './components/ServiceHelp.vue'
import SidebarAccount from './components/SidebarAccount.vue'
import SidebarNavigation from './components/SidebarNavigation.vue'
import AccountHome from './mobile/AccountHome.vue'
import MobileNavigation from './mobile/MobileNavigation.vue'
import DataManager from './components/DataManagerServer.vue'
import {role,currentPage,menus,roleNames,navigate,logout,confirmAction,toast,modal,visibleModalFields,closeModal,submitModal,openForm,dataRevision,storageStatus,retryPersistence,exportDemoBackup,currentUser,authReady,bootstrap,state} from './store'
// 【前端】【工作台】登录后只加载当前角色的页面，其他角色的管理表单无需随登录页下载。
const StudentPages = defineAsyncComponent(() => import('./pages/StudentPages.vue'))
const DoctorPages = defineAsyncComponent(() => import('./pages/DoctorPages.vue'))
const AdminPages = defineAsyncComponent(() => import('./pages/AdminPages.vue'))
const passwordOpen=ref(false)
// 【前端】功能模块 · 系统登录页面与公共布局开发
const dataTools=ref(false),mobileMenu=ref(false),sidebarCollapsed=ref(false)
const mobileQuery=window.matchMedia('(max-width: 760px)'),isMobile=ref(mobileQuery.matches)
const studentH5=computed(()=>isMobile.value&&role.value==='student')
const doctorH5=computed(()=>isMobile.value&&role.value==='doctor')
const resize=event=>{isMobile.value=event.matches;mobileMenu.value=false}
onMounted(()=>{bootstrap();mobileQuery.addEventListener('change',resize)})
onUnmounted(()=>mobileQuery.removeEventListener('change',resize))
watch(()=>modal.values.hospitalId,()=>{const field=modal.fields.find(f=>f.key==='doctorId');if(modal.open&&field&&typeof field.options==='function'&&modal.values.doctorId&&!field.options(modal.values).some(o=>o.value===modal.values.doctorId))modal.values.doctorId=''})
watch(role,()=>{if(!role.value)passwordOpen.value=false;mobileMenu.value=false;sidebarCollapsed.value=false})
const title=computed(()=>currentPage.value==='account'?'我的':menus[role.value]?.find(x=>x[0]===currentPage.value)?.[1]||'健康首页')
function passwordForm(){mobileMenu.value=false;passwordOpen.value=true}
function openBackup(){mobileMenu.value=false;dataTools.value=true}
// 【前端】【退出登录】退出前提醒当前用户，确认后清理登录会话及未发送的草稿。
function requestLogout(){
  mobileMenu.value=false
  const message=role.value==='admin'?'退出后需要重新登录。':'退出后需要重新登录，未发送的问诊草稿会清空。'
  confirmAction('退出登录',message,logout,'确认退出')
}
// 【前端】 【使用帮助】从侧栏或手机端打开当前角色的帮助内容。
function help(){
  mobileMenu.value=false
  openForm({title:'校园健康服务帮助',fields:[{type:'serviceHelp'}]})
}
function nav(page){navigate(page);mobileMenu.value=false}
let previousFocus
watch(()=>modal.open,async open=>{if(open){previousFocus=document.activeElement;await nextTick();document.querySelector('.modal .help-topic,.modal .consultation-facts button,.modal input,.modal textarea,.modal select,.modal .btn-primary')?.focus()}else previousFocus?.focus?.()})
// 【前端】功能模块 · 前端表单与数据展示组件优化
const examEntry = ref(null)
function dismissModal() {
  if (examEntry.value) examEntry.value.leave()
  else closeModal()
}
function dialogKeys(event){if(event.key==='Escape')dismissModal();if(event.key==='Tab'){const items=[...event.currentTarget.querySelectorAll('button,input,select,textarea')].filter(node=>!node.disabled);if(!items.length)return;const first=items[0],last=items.at(-1);if(event.shiftKey&&document.activeElement===first){last.focus();event.preventDefault()}else if(!event.shiftKey&&document.activeElement===last){first.focus();event.preventDefault()}}}
</script>
<template>
  <div v-if="!authReady" class="boot-screen" role="status"><UiIcon name="pulse" :size="34"/><strong>校园健康</strong><span>正在连接健康服务…</span></div>
  <LoginPage v-else-if="!role"/>
  <div v-else class="app-shell" :class="{'sidebar-collapsed':sidebarCollapsed,'student-h5':studentH5,'doctor-h5':doctorH5}" :data-role="role" :data-page="currentPage" @keydown.esc="mobileMenu=false">
    <button v-if="mobileMenu" class="nav-scrim" aria-label="关闭导航遮罩" @click="mobileMenu=false"></button>
    <aside id="app-sidebar" class="sidebar" :class="{expanded:mobileMenu}" :inert="isMobile&&!mobileMenu">
      <div class="sidebar-brand-row"><a class="brand" href="#" @click.prevent="nav('overview')"><span class="brand-mark"><UiIcon name="pulse" :size="25"/></span><span class="brand-title">校园健康<small>校园健康服务平台</small></span></a><button class="icon-button sidebar-fold" :aria-label="sidebarCollapsed?'展开侧栏':'收起侧栏'" :title="sidebarCollapsed?'展开侧栏':'收起侧栏'" @click="sidebarCollapsed=!sidebarCollapsed"><UiIcon name="chevron" :size="16"/></button></div>
      <div class="workspace-label"><span>{{roleNames[role]}}工作空间</span></div>
      <SidebarNavigation :role="role" :page="currentPage" :items="menus[role]" :compact="sidebarCollapsed&&!isMobile" :review-count="state.submissions.filter(x=>x.status==='待审核').length" @select="nav"/>
      <SidebarAccount v-if="!studentH5&&!doctorH5" :compact="sidebarCollapsed&&!isMobile"
        @help="help" @password="passwordForm" @logout="requestLogout" @backup="openBackup"/>
    </aside>
    <div class="main-shell">
      <header class="topbar">
        <div class="breadcrumb">
          <button class="icon-button mobile-toggle" aria-label="打开导航" :aria-expanded="mobileMenu" aria-controls="app-sidebar" @click="mobileMenu=!mobileMenu"><UiIcon name="grid"/></button>
          <span>健康服务平台</span><UiIcon name="chevron" :size="13"/><strong>{{title}}</strong>
        </div>
      </header>
      <div v-if="currentUser?.mustChangePassword" class="password-notice">首次登录请先修改初始密码。<button class="link-button" @click="passwordForm">立即修改</button></div>
      <main :key="role+dataRevision" class="content">
        <AccountHome v-if="currentPage==='account'" @password="passwordForm" @help="help" @logout="requestLogout"/>
        <StudentPages v-if="role==='student'" :mobile="studentH5"/><DoctorPages v-else-if="role==='doctor'" :mobile="doctorH5"/><AdminPages v-else/></main>
      <footer class="app-footer"><span>校园健康 · 关心每一个你</span></footer>
    </div>
    <MobileNavigation v-if="studentH5||doctorH5" :role="role" :page="currentPage" :inert="mobileMenu" @select="nav"/>
  </div>
  <AccountSecurity v-if="passwordOpen" @close="passwordOpen=false"/><DataManager v-model="dataTools"/><div v-if="storageStatus.error" class="storage-warning" role="alert"><span>{{storageStatus.error}}</span><button v-if="role==='admin'" class="btn btn-small" @click="exportDemoBackup">导出业务数据</button><button v-if="!storageStatus.blocked" class="btn btn-small" @click="retryPersistence">重试连接</button></div><div v-if="toast" class="toast" role="status"><UiIcon name="check" :size="18"/>{{toast}}</div>
  <div v-if="modal.open" class="modal-backdrop" @click.self="dismissModal"><section class="modal" :class="{'exam-modal':modal.fields[0]?.type==='examEntry','archive-modal':modal.fields[0]?.type==='consultationFacts'}" role="dialog" aria-modal="true" aria-labelledby="modal-title" @keydown="dialogKeys"><div class="modal-heading"><h2 id="modal-title">{{modal.title}}</h2><button class="icon-button" aria-label="关闭对话框" :disabled="modal.busy" @click="dismissModal"><UiIcon name="close"/></button></div><p v-if="modal.description" class="modal-description">{{modal.description}}</p>
    <ExamEntry v-if="modal.fields[0]?.type==='examEntry'" ref="examEntry" :appointment="modal.values.appointment" :earliest="modal.values.earliest" :today="modal.values.today" @close="closeModal"/>
    <ServiceHelp v-else-if="modal.fields[0]?.type==='serviceHelp' && role" :role="role" :page="currentPage" :mobile="studentH5||doctorH5" @close="closeModal"/>
    <form v-else @submit.prevent="submitModal"><div class="modal-fields">
    <template v-for="f in visibleModalFields" :key="f.key">
      <ExamTeamEditor v-if="f.type==='examTeam'" v-model="modal.values.team" :form="modal.values" :disabled="modal.busy"/>
      <ConsultationFacts v-else-if="f.type==='consultationFacts'" v-model="modal.values[f.key]" :field="f" :disabled="modal.busy"/>
      <PhraseTextarea v-else-if="f.phrases" v-model="modal.values[f.key]" :field="f" :disabled="modal.busy" :prefix="f.prefix?.(modal.values)"/>
      <label v-else class="field" :class="{wide:f.wide,'checkbox-field':f.type==='checkbox'}"><span>{{f.label}}<b v-if="f.required" class="required"> *</b></span><input v-if="f.type==='checkbox'" v-model="modal.values[f.key]" type="checkbox"/><textarea v-else-if="f.type==='textarea'" v-model="modal.values[f.key]" :placeholder="f.placeholder" :rows="f.rows||4" :maxlength="f.maxlength||1000" :required="typeof f.required==='function'?f.required(modal.values):f.required"></textarea><select v-else-if="f.type==='select'" v-model="modal.values[f.key]" :required="typeof f.required==='function'?f.required(modal.values):f.required"><option value="" disabled>请选择{{f.label}}</option><option v-for="o in (typeof f.options==='function'?f.options(modal.values):f.options)" :key="o.value??o" :value="o.value??o">{{o.label??o}}</option></select><input v-else v-model="modal.values[f.key]" :type="f.type||'text'" :placeholder="f.placeholder" :min="f.min" :max="f.max" :step="f.type==='number'?'any':undefined" :maxlength="f.maxlength||150" :required="typeof f.required==='function'?f.required(modal.values):f.required"/><small v-if="typeof f.hint==='function'" class="selection-hint" aria-live="polite">{{f.hint(modal.values)}}</small><small v-else-if="f.hint">{{f.hint}}</small></label>
    </template>
  </div><p v-if="modal.error" class="form-error" role="alert">{{modal.error}}</p><div class="modal-actions"><button type="button" class="btn" :disabled="modal.busy" @click="closeModal">取消</button><button type="submit" class="btn btn-primary" :disabled="modal.busy">{{modal.busy?'处理中…':modal.submitText}}</button></div></form></section></div>
</template>
