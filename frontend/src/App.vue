<script setup>
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import UiIcon from './components/UiIcon.vue'
import LoginPage from './components/LoginPage.vue'
import StudentPages from './pages/StudentPages.vue'
import DoctorPages from './pages/DoctorPages.vue'
import AdminPages from './pages/AdminPages.vue'
import DataManager from './components/DataManagerServer.vue'
import {role,currentPage,menus,roleNames,roleDisplay,navigate,logout,toast,modal,closeModal,submitModal,openForm,dataRevision,storageStatus,retryPersistence,exportDemoBackup,currentUser,authReady,bootstrap,changePassword,state} from './store'
const dataTools=ref(false),mobileMenu=ref(false),sidebarCollapsed=ref(false)
const mobileQuery=window.matchMedia('(max-width: 760px)'),isMobile=ref(mobileQuery.matches)
const resize=event=>{isMobile.value=event.matches;mobileMenu.value=false}
onMounted(()=>{bootstrap();mobileQuery.addEventListener('change',resize)})
onUnmounted(()=>mobileQuery.removeEventListener('change',resize))
watch(()=>modal.values.hospitalId,()=>{const field=modal.fields.find(f=>f.key==='doctorId');if(modal.open&&field&&typeof field.options==='function'&&modal.values.doctorId&&!field.options(modal.values).some(o=>o.value===modal.values.doctorId))modal.values.doctorId=''})
watch(role,()=>{mobileMenu.value=false;sidebarCollapsed.value=false})
const title=computed(()=>menus[role.value]?.find(x=>x[0]===currentPage.value)?.[1]||'健康首页')
const navigationGroups=computed(()=>{
 const items=menus[role.value]||[]
 if(role.value==='admin')return[{title:'工作空间',items:items.slice(0,1)},{title:'健康服务管理',items:items.slice(1,9)},{title:'问卷与评估',items:items.slice(9,12)},{title:'平台设置',items:items.slice(12)}]
 return[{title:'工作空间',items:items.slice(0,1)},{title:role.value==='doctor'?'诊疗与审核':'健康服务',items:items.slice(1,role.value==='doctor'?items.length:5)},...(role.value==='student'?[{title:'我的信息',items:items.slice(5)}]:[])]
})
function passwordForm(){openForm({title:'修改登录密码',description:'密码需为 10–72 位，并同时包含字母和数字。修改后需要重新登录。',fields:[{key:'currentPassword',label:'当前密码',type:'password',required:true,wide:true},{key:'newPassword',label:'新密码',type:'password',required:true,wide:true,maxlength:72},{key:'confirmPassword',label:'再次输入新密码',type:'password',required:true,wide:true,maxlength:72}],onSubmit:async v=>{if(v.newPassword!==v.confirmPassword)throw Error('两次输入的新密码不一致。');await changePassword(v)}})}
function help(){openForm({title:'校园健康服务帮助',description:role.value==='student'?'在体检预约中选择医院和时段，提交后可在“我的预约”查看进度。健康问诊由医生接诊后继续沟通；体检、问诊及评估记录可在健康档案查看。':'通过左侧导航处理当前角色的健康服务。操作前请核对人员、时间及记录状态；档案与历史记录保留原始来源。账号问题可由管理员重置密码。',submitText:'知道了',onSubmit:()=>{}})}
function nav(page){navigate(page);mobileMenu.value=false}
let previousFocus
watch(()=>modal.open,async open=>{if(open){previousFocus=document.activeElement;await nextTick();document.querySelector('.modal input,.modal textarea,.modal select,.modal .btn-primary')?.focus()}else previousFocus?.focus?.()})
function dialogKeys(event){if(event.key==='Escape')closeModal();if(event.key==='Tab'){const items=[...event.currentTarget.querySelectorAll('button,input,select,textarea')].filter(node=>!node.disabled);if(!items.length)return;const first=items[0],last=items.at(-1);if(event.shiftKey&&document.activeElement===first){last.focus();event.preventDefault()}else if(!event.shiftKey&&document.activeElement===last){first.focus();event.preventDefault()}}}
</script>
<template>
  <div v-if="!authReady" class="boot-screen" role="status"><UiIcon name="pulse" :size="34"/><strong>校园健康</strong><span>正在连接健康服务…</span></div>
  <LoginPage v-else-if="!role"/>
  <div v-else class="app-shell" :class="{'sidebar-collapsed':sidebarCollapsed}" :data-role="role" :data-page="currentPage" @keydown.esc="mobileMenu=false">
    <button v-if="mobileMenu" class="nav-scrim" aria-label="关闭导航遮罩" @click="mobileMenu=false"></button>
    <aside id="app-sidebar" class="sidebar" :class="{expanded:mobileMenu}" :inert="isMobile&&!mobileMenu">
      <div class="sidebar-brand-row"><a class="brand" href="#" @click.prevent="nav('overview')"><span class="brand-mark"><UiIcon name="pulse" :size="25"/></span><span class="brand-title">校园健康<small>CAMPUS HEALTH</small></span></a><button class="icon-button sidebar-fold" :aria-label="sidebarCollapsed?'展开侧栏':'收起侧栏'" :title="sidebarCollapsed?'展开侧栏':'收起侧栏'" @click="sidebarCollapsed=!sidebarCollapsed"><UiIcon name="chevron" :size="16"/></button></div>
      <div class="workspace-label"><span>{{roleNames[role]}}工作空间</span></div>
      <nav aria-label="主导航"><section v-for="group in navigationGroups" :key="group.title" class="nav-group"><h2 class="nav-group-label">{{group.title}}</h2><button v-for="item in group.items" :key="item[0]" :class="{active:currentPage===item[0]}" :aria-label="item[1]" :aria-current="currentPage===item[0]?'page':undefined" :title="sidebarCollapsed?item[1]:undefined" @click="nav(item[0])"><UiIcon :name="item[2]" :size="19"/><span class="nav-title">{{item[1]}}</span><span v-if="item[0]==='review'&&state.submissions.some(x=>x.status==='待审核')" class="nav-count">{{state.submissions.filter(x=>x.status==='待审核').length}}</span></button></section></nav>
      <div class="sidebar-bottom"><div class="side-help"><UiIcon name="heart" :size="21"/><div><strong>健康，一直在身边</strong><p>每一天，都值得好好关心。</p></div></div><button v-if="role==='admin'" class="reset-button" aria-label="数据与备份" @click="dataTools=true"><UiIcon name="folder" :size="17"/><span>数据与备份</span></button></div>
    </aside>
    <div class="main-shell">
      <header class="topbar"><div class="breadcrumb"><button class="icon-button mobile-toggle" aria-label="打开导航" :aria-expanded="mobileMenu" aria-controls="app-sidebar" @click="mobileMenu=!mobileMenu"><UiIcon name="grid"/></button><span>健康服务平台</span><UiIcon name="chevron" :size="13"/><strong>{{title}}</strong></div><div class="topbar-actions"><span class="demo-badge">校园健康服务</span><button class="icon-button help-button" aria-label="使用帮助" title="使用帮助" @click="help"><UiIcon name="info" :size="19"/></button><button class="icon-button" aria-label="修改密码" title="修改密码" @click="passwordForm"><UiIcon name="settings" :size="19"/></button><span class="topbar-divider"></span><div class="account"><span class="avatar" :class="role">{{roleDisplay[role].slice(0,1)}}</span><div>{{roleDisplay[role]}}<small>{{roleNames[role]}}</small></div></div><button class="icon-button" aria-label="退出登录" title="退出登录" @click="logout"><UiIcon name="logout" :size="18"/></button></div></header>
      <div v-if="currentUser?.mustChangePassword" class="password-notice">首次登录请先修改初始密码。<button class="link-button" @click="passwordForm">立即修改</button></div>
      <main :key="role+dataRevision" class="content"><StudentPages v-if="role==='student'"/><DoctorPages v-else-if="role==='doctor'"/><AdminPages v-else/></main>
      <footer class="app-footer"><span>校园健康 · 关心每一个你</span></footer>
    </div>
  </div>
  <DataManager v-model="dataTools"/><div v-if="storageStatus.error" class="storage-warning" role="alert"><span>{{storageStatus.error}}</span><button v-if="role==='admin'" class="btn btn-small" @click="exportDemoBackup">导出业务数据</button><button v-if="!storageStatus.blocked" class="btn btn-small" @click="retryPersistence">重试连接</button></div><div v-if="toast" class="toast" role="status"><UiIcon name="check" :size="18"/>{{toast}}</div>
  <div v-if="modal.open" class="modal-backdrop" @click.self="closeModal"><section class="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title" @keydown="dialogKeys"><div class="modal-heading"><h2 id="modal-title">{{modal.title}}</h2><button class="icon-button" aria-label="关闭对话框" @click="closeModal"><UiIcon name="close"/></button></div><p v-if="modal.description" class="modal-description">{{modal.description}}</p><form @submit.prevent="submitModal"><div class="modal-fields"><label v-for="f in modal.fields" :key="f.key" class="field" :class="{wide:f.wide}"><span>{{f.label}}<b v-if="f.required" class="required"> *</b></span><textarea v-if="f.type==='textarea'" v-model="modal.values[f.key]" :placeholder="f.placeholder" :rows="f.rows||4" :maxlength="f.maxlength||1000" :required="typeof f.required==='function'?f.required(modal.values):f.required"></textarea><select v-else-if="f.type==='select'" v-model="modal.values[f.key]" :required="f.required"><option value="" disabled>请选择{{f.label}}</option><option v-for="o in (typeof f.options==='function'?f.options(modal.values):f.options)" :key="o.value??o" :value="o.value??o">{{o.label??o}}</option></select><input v-else v-model="modal.values[f.key]" :type="f.type||'text'" :placeholder="f.placeholder" :min="f.min" :max="f.max" :step="f.type==='number'?'any':undefined" :maxlength="f.maxlength||150" :required="f.required"/><small v-if="f.hint">{{f.hint}}</small></label></div><p v-if="modal.error" class="form-error" role="alert">{{modal.error}}</p><div class="modal-actions"><button type="button" class="btn" @click="closeModal">取消</button><button type="submit" class="btn btn-primary" :disabled="modal.busy">{{modal.busy?'处理中…':modal.submitText}}</button></div></form></section></div>
</template>
