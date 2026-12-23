<script setup>
// 【前端】【数据管理】提供管理端数据操作界面，实际数据由服务器维护。
// 【前端】【数据与备份】管理员导出业务资料和日志，完整数据库备份与恢复通过项目 BAT 入口处理。
import {ref,watch,nextTick} from 'vue'
import UiIcon from './UiIcon.vue'
import {state,storageStatus,exportDemoBackup} from '../store'
const props=defineProps({modelValue:Boolean}),emit=defineEmits(['update:modelValue']),panel=ref(null)
let previousFocus
const close=()=>emit('update:modelValue',false)
watch(()=>props.modelValue,async open=>{if(open){previousFocus=document.activeElement;await nextTick();panel.value?.querySelector('button')?.focus()}else previousFocus?.focus?.()})
function keys(e){if(e.key==='Escape')close();if(e.key==='Tab'){const items=[...panel.value.querySelectorAll('button')].filter(n=>!n.disabled),first=items[0],last=items.at(-1);if(e.shiftKey&&document.activeElement===first){last.focus();e.preventDefault()}else if(!e.shiftKey&&document.activeElement===last){first.focus();e.preventDefault()}}}
</script>
<template><div v-if="modelValue" class="modal-backdrop" @click.self="close"><section ref="panel" class="modal data-manager" role="dialog" aria-modal="true" aria-labelledby="data-title" @keydown="keys"><div class="modal-heading"><h2 id="data-title">数据与备份</h2><button class="icon-button" aria-label="关闭数据工具" @click="close"><UiIcon name="close"/></button></div><p class="modal-description">业务资料保存在服务器上。更换浏览器后，登录同一账号即可查看。</p><div class="backup-counts"><span><strong>{{state.users.filter(u=>u.role==='学生').length}}</strong> 位学生</span><span><strong>{{state.appointments.length}}</strong> 条预约</span><span><strong>{{state.records.length}}</strong> 条健康档案</span><span><strong>{{state.submissions.length}}</strong> 份问卷回答</span></div><section class="backup-section"><h3>导出业务数据</h3><p>导出当前数据库中的业务资料和日志，不包含密码、登录会话或 API 密钥。</p><button class="btn btn-primary" @click="exportDemoBackup">导出业务 JSON</button><small v-if="storageStatus.lastSaved">最近同步：{{storageStatus.lastSaved}}</small></section><section class="backup-section"><h3>完整数据库备份与恢复</h3><p>在项目根目录双击“备份数据库.bat”生成 SQL 备份。备份保存在 backups 文件夹；需要恢复时运行“恢复数据库.bat”，按提示选择备份文件。</p><p>恢复前会自动备份当前数据库，恢复完成后需要重新登录。</p></section></section></div></template>
