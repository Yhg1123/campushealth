<script setup>
// 【前端】【页面导航】根据角色菜单渲染侧栏入口并标记当前页面。
import {computed, ref, watch} from 'vue'
import UiIcon from './UiIcon.vue'

const props = defineProps({role:String, page:String, items:Array, compact:Boolean, reviewCount:Number})
defineEmits(['select'])
const expanded = ref([])
const definitions = {
  admin: [
    // 【前端】【工作空间】管理员总览，医生与学生的工作空间入口见下方各角色定义。
    ['workspace', '工作空间', 'grid', ['overview']],
    // 【前端】【人员与科室】人员与账号、医生管理和校医院科室共用这组导航。
    ['people', '人员与科室', 'users', ['users', 'doctors', 'hospitals']],
    // 【前端】【体检服务】依次打开体检类型、体检排班和预约管理。
    ['checkups', '体检服务', 'calendar', ['types', 'schedules', 'appointments']],
    // 【前端】【问诊与档案】查看问诊管理与学生健康档案。
    ['care', '问诊与档案', 'folder', ['consultations', 'records']],
    // 【前端】【问卷与评估】问卷管理、评估规则、评级与风险记录和病情预测管理。
    ['assessment', '问卷与评估', 'clipboard', ['surveys', 'rules', 'assessments', 'predictions']],
    // 【前端】【平台设置】活动与海报、操作日志的侧栏入口。
    ['settings', '平台设置', 'settings', ['banners', 'audit']]
  ],
  doctor: [
    ['workspace', '工作空间', 'grid', ['overview', 'attendance']],
    // 【前端】【诊疗服务】问诊处理、体检预约、体检结果录入。
    ['care', '诊疗服务', 'pulse', ['consultations', 'appointments', 'results']],
    // 【前端】【问卷与档案】问卷审核、风险复核与授权健康档案。
    ['records', '问卷与档案', 'clipboard', ['review', 'predictions', 'records']]
  ],
  student: [
    ['workspace', '工作空间', 'grid', ['overview']],
    // 【前端】【健康服务】找医生、体检预约和健康问诊。
    ['care', '健康服务', 'heart', ['doctors', 'appointments', 'consultations']],
    // 【前端】【健康记录】学生查看档案、问卷、评级与风险提示及病情预测。
    ['records', '健康记录', 'folder', ['records', 'surveys', 'assessments', 'predictions']],
    // 【前端】【我的信息】学生维护个人资料的入口。
    ['profile', '我的信息', 'user', ['profile']]
  ]
}
const groups = computed(() => (definitions[props.role] || []).map(([id, title, icon, pages]) => ({
  id, title, icon, items:pages.map(page => props.items?.find(item => item[0] === page)).filter(Boolean)
})).filter(group => group.items.length))
const activeGroup = computed(() => groups.value.find(group => group.items.some(item => item[0] === props.page))?.id)
watch(() => props.role, () => { expanded.value = [] })
watch([activeGroup, () => props.page, () => props.role], () => {
  if (activeGroup.value && !expanded.value.includes(activeGroup.value)) expanded.value.push(activeGroup.value)
}, {immediate:true})
function toggle(id) {
  expanded.value = expanded.value.includes(id) ? expanded.value.filter(value => value !== id) : [...expanded.value, id]
}
const listId = id => `nav-${props.role}-${id}`
</script>

<template>
  <nav class="sidebar-navigation" aria-label="主导航">
    <section v-for="group in groups" :key="group.id" class="nav-group" :data-nav-group="group.id">
      <h2 v-if="!compact" class="nav-group-heading">
        <button class="nav-group-toggle" :class="{'group-current':activeGroup===group.id}"
          :aria-expanded="expanded.includes(group.id)" :aria-controls="listId(group.id)" @click="toggle(group.id)">
          <UiIcon :name="group.icon" :size="17"/>
          <span>{{group.title}}</span>
          <UiIcon class="nav-group-chevron" name="chevron" :size="14"/>
        </button>
      </h2>
      <div v-show="compact || expanded.includes(group.id)" :id="listId(group.id)" class="nav-group-items">
        <button v-for="item in group.items" :key="item[0]" class="nav-link" :class="{active:page===item[0]}"
          :aria-label="item[1]" :aria-current="page===item[0]?'page':undefined" :title="compact?item[1]:undefined" @click="$emit('select',item[0])">
          <UiIcon :name="item[2]" :size="18"/><span class="nav-title">{{item[1]}}</span>
          <span v-if="item[0]==='review' && reviewCount" class="nav-count">{{reviewCount}}</span>
        </button>
      </div>
    </section>
  </nav>
</template>

<style scoped>
.sidebar-navigation .nav-group { gap:0; margin-bottom:7px; }
.nav-group-heading { margin:0; font-size:inherit; }
.sidebar-navigation .nav-group-toggle { width:100%; min-height:42px; padding:10px 11px; gap:10px; color:#64748b; font-size:13px; font-weight:600; }
.nav-group-toggle>span { flex:1; }
.sidebar-navigation .nav-group-toggle:hover { background:#f3f6fb; color:#2f6fed; }
.sidebar-navigation .nav-group-toggle.group-current { color:#2f6fed; }
.nav-group-chevron { flex-shrink:0; color:#97a5b8; transition:transform .16s ease; }
.nav-group-toggle[aria-expanded="true"] .nav-group-chevron { transform:rotate(90deg); }
.nav-group-items { display:flex; flex-direction:column; gap:3px; padding:3px 0 5px 12px; margin-left:18px; border-left:1px solid #e6edf7; }
.sidebar-navigation .nav-link { width:100%; min-height:40px; padding:9px 10px; gap:9px; font-size:13px; border-radius:7px; }
.sidebar-navigation .nav-link.active::before { left:-14px; width:3px; height:18px; border-radius:2px; }
.sidebar-navigation button:focus-visible { outline:2px solid #6b9cff; outline-offset:2px; }
@media(min-width:761px) {
  .sidebar-collapsed .nav-group-items { padding:0; margin:0; border:0; }
}
@media(prefers-reduced-motion:reduce) { .nav-group-chevron { transition:none; } }
</style>
