<script setup>
// 【前端】【列表操作】统一渲染表格行内操作入口及不可用状态。
import UiIcon from './UiIcon.vue'

defineProps({icon:String, tone:{type:String, default:'primary'}})
</script>

<template>
  <button type="button" class="table-action" :class="`table-action-${tone}`">
    <UiIcon v-if="icon" :name="icon" :size="15"/>
    <span><slot/></span>
  </button>
</template>

<style scoped>
.table-action {
  display:inline-flex;
  align-items:center;
  justify-content:center;
  flex-shrink:0;
  gap:6px;
  min-height:36px;
  padding:7px 11px;
  border:1px solid #d5e3fc;
  border-radius:8px;
  background:#eef4ff;
  color:#2c61c9;
  font-size:12px;
  font-weight:500;
  line-height:1.5;
  white-space:nowrap;
  text-decoration:none;
  cursor:pointer;
}
.table-action svg { flex:none; }
.table-action:not(:disabled):hover { background:#e2edff; border-color:#bfd3f7; color:#204fae; }
.table-action:focus-visible { outline:2px solid #477bd3; outline-offset:2px; }
.table-action-neutral { background:#fff; border-color:#dce4ef; color:#475d78; }
.table-action-danger { background:#fff7f7; border-color:#f0d6d6; color:#a83e48; }
.table-action-danger:not(:disabled):hover { background:#ffeded; border-color:#e7aeb4; color:#932c37; }
.table-action-danger:focus-visible { outline-color:#d98b94; }
.table-action:disabled { opacity:.55; cursor:not-allowed; }
@media(max-width:760px), (pointer:coarse) { .table-action { min-height:44px; padding:10px 11px; } }
</style>
