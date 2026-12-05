<script setup>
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
  gap:7px;
  min-height:34px;
  padding:7px 11px;
  border:1px solid #dce7fb;
  border-radius:7px;
  background:#eef4ff;
  color:#2c61c9;
  font-size:12px;
  font-weight:500;
  line-height:1.5;
  white-space:nowrap;
  text-decoration:none;
  cursor:pointer;
}
.table-action:hover { background:#e2edff; border-color:#bfd3f7; color:#204fae; }
.table-action:focus-visible { outline:2px solid #6498f1; outline-offset:3px; }
.table-action-danger { background:#fff; border-color:#dce2eb; color:#6b7483; }
.table-action-danger:hover { background:#fff5f5; border-color:#edc5c9; color:#b4434e; }
.table-action-danger:focus-visible { outline-color:#d98b94; }
.table-action:disabled { opacity:.55; cursor:not-allowed; }
@media(pointer:coarse) { .table-action { min-height:44px; padding:10px 12px; } }
</style>
