<template>
  <CrudView
    title="体检类型"
    subtitle="维护体检套餐，学生预约时选择对应套餐"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ status: 1, price: 0 }"
    keyword-placeholder="输入套餐名称搜索"
    show-status-filter
    status-on-text="上架"
    status-off-text="下架"
    dialog-width="680px"
  />
</template>

<script setup>
import CrudView from '@/components/CrudView.vue'
import { checkupTypePage, checkupTypeRemove, checkupTypeSave, checkupTypeUpdate } from '@/api/basic'

const columns = [
  { prop: 'name', label: '套餐名称', minWidth: 160 },
  { prop: 'price', label: '价格(元)', width: 110 },
  { prop: 'items', label: '检查项目', minWidth: 260 },
  { prop: 'suitableCrowd', label: '建议人群', width: 160 },
  { prop: 'status', label: '状态', width: 90, type: 'switch' }
]

const fields = [
  { prop: 'name', label: '套餐名称', required: true },
  { prop: 'price', label: '价格(元)', type: 'number', precision: 2, min: 0, step: 10 },
  { prop: 'items', label: '检查项目', type: 'textarea', placeholder: '多个项目用英文逗号分隔' },
  { prop: 'suitableCrowd', label: '建议人群' },
  { prop: 'description', label: '套餐说明', type: 'textarea' },
  { prop: 'status', label: '状态', type: 'switch', activeText: '上架', inactiveText: '下架' }
]

const api = {
  page: checkupTypePage,
  save: checkupTypeSave,
  update: checkupTypeUpdate,
  remove: checkupTypeRemove
}
</script>
