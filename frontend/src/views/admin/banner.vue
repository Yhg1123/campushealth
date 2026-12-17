<template>
  <CrudView
    title="轮播图管理"
    subtitle="用于学生端首页的轮播展示，建议尺寸 1200×400"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ status: 1, sort: 0 }"
    keyword-placeholder="输入标题搜索"
    show-status-filter
    status-on-text="显示"
    status-off-text="隐藏"
  />
</template>

<script setup>
import CrudView from '@/components/CrudView.vue'
import { bannerPage, bannerRemove, bannerSave, bannerUpdate } from '@/api/basic'

const columns = [
  { prop: 'title', label: '标题', minWidth: 160 },
  { prop: 'imageUrl', label: '图片', width: 90, type: 'image' },
  { prop: 'linkUrl', label: '跳转地址', minWidth: 150 },
  { prop: 'sort', label: '排序', width: 80 },
  { prop: 'status', label: '状态', width: 90, type: 'switch' },
  { prop: 'remark', label: '备注', minWidth: 140 },
  { prop: 'createTime', label: '创建时间', width: 170 }
]

const fields = [
  { prop: 'title', label: '标题', required: true },
  { prop: 'imageUrl', label: '图片', type: 'image', required: true },
  { prop: 'linkUrl', label: '跳转地址', placeholder: '如 /student/appointment，可留空' },
  { prop: 'sort', label: '排序', type: 'number' },
  { prop: 'status', label: '状态', type: 'switch', activeText: '显示', inactiveText: '隐藏', span: 24 },
  { prop: 'remark', label: '备注', type: 'textarea' }
]

const api = { page: bannerPage, save: bannerSave, update: bannerUpdate, remove: bannerRemove }
</script>
