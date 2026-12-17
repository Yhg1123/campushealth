<template>
  <CrudView
    title="管理员信息"
    subtitle="系统管理员账号维护，新增账号初始密码为 123456"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ status: 1 }"
    keyword-placeholder="输入姓名 / 账号搜索"
    show-status-filter
    :action-width="210"
  >
    <template #actions="{ row }">
      <el-button link type="primary" @click="edit(row)">编辑</el-button>
      <el-button link type="warning" @click="resetPwd(row)">重置密码</el-button>
      <el-button link type="danger" @click="remove(row)">删除</el-button>
    </template>
  </CrudView>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import CrudView from '@/components/CrudView.vue'
import { useConfirm } from '@/composables/useConfirm'
import { adminPage, adminRemove, adminResetPwd, adminSave, adminUpdate } from '@/api/user'

const crud = ref()
const { confirm, confirmDelete } = useConfirm()

const columns = [
  { prop: 'username', label: '登录账号', width: 140 },
  { prop: 'name', label: '姓名', width: 110 },
  { prop: 'phone', label: '联系电话', width: 140 },
  { prop: 'email', label: '邮箱', minWidth: 180 },
  { prop: 'status', label: '状态', width: 90, type: 'switch' },
  { prop: 'createTime', label: '创建时间', width: 170 }
]

const fields = [
  { prop: 'username', label: '登录账号', required: true },
  { prop: 'name', label: '姓名', required: true },
  { prop: 'phone', label: '联系电话' },
  { prop: 'email', label: '邮箱' },
  { prop: 'status', label: '状态', type: 'switch', activeText: '启用', inactiveText: '禁用' }
]

const api = { page: adminPage, save: adminSave, update: adminUpdate, remove: adminRemove }

function edit(row) {
  crud.value.openEdit(row)
}

async function resetPwd(row) {
  const ok = await confirm(`确定将「${row.name}」的登录密码重置为 123456 吗？`, {
    title: '重置密码',
    confirmText: '重置'
  })
  if (!ok) return
  try {
    await adminResetPwd(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch {
    // 错误提示已统一处理
  }
}

async function remove(row) {
  const ok = await confirmDelete(row.name)
  if (!ok) return
  try {
    await adminRemove(row.id)
    ElMessage.success('删除成功')
    crud.value.load()
  } catch {
    // 错误提示已统一处理
  }
}
</script>
