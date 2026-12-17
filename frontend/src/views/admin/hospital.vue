<template>
  <CrudView
    title="医院信息"
    subtitle="维护可预约的校医院及合作医院"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ status: 1 }"
    keyword-placeholder="输入医院名称 / 地址搜索"
    show-status-filter
    status-on-text="可预约"
    status-off-text="停用"
    dialog-width="680px"
  />
</template>

<script setup>
import CrudView from '@/components/CrudView.vue'
import { hospitalPage, hospitalRemove, hospitalSave, hospitalUpdate } from '@/api/basic'

const columns = [
  { prop: 'name', label: '医院名称', minWidth: 180 },
  { prop: 'level', label: '等级', width: 100 },
  { prop: 'address', label: '地址', minWidth: 200 },
  { prop: 'phone', label: '联系电话', width: 140 },
  { prop: 'timeSlots', label: '可预约时段', minWidth: 200 },
  { prop: 'status', label: '状态', width: 100, type: 'switch' }
]

const fields = [
  { prop: 'name', label: '医院名称', required: true },
  {
    prop: 'level',
    label: '医院等级',
    type: 'select',
    options: [
      { label: '三甲', value: '三甲' },
      { label: '三乙', value: '三乙' },
      { label: '二甲', value: '二甲' },
      { label: '校医院', value: '校医院' }
    ]
  },
  { prop: 'address', label: '地址' },
  { prop: 'phone', label: '联系电话' },
  { prop: 'timeSlots', label: '可预约时段', placeholder: '如 08:00-10:00,10:00-12:00' },
  { prop: 'imageUrl', label: '医院图片', type: 'image' },
  { prop: 'description', label: '简介', type: 'textarea' },
  { prop: 'status', label: '状态', type: 'switch', activeText: '可预约', inactiveText: '停用' }
]

const api = { page: hospitalPage, save: hospitalSave, update: hospitalUpdate, remove: hospitalRemove }
</script>
