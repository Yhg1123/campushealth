<template>
  <CrudView
    title="高校学生信息"
    subtitle="学生账号与基础信息维护，登录账号默认与学号一致"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ status: 1, gender: '男' }"
    keyword-placeholder="输入姓名 / 学号 / 手机号搜索"
    show-status-filter
    status-on-text="在读"
    status-off-text="离校"
    dialog-width="760px"
    :action-width="210"
    ref="crud"
  >
    <template #actions="{ row }">
      <el-button link type="primary" @click="crud.openEdit(row)">编辑</el-button>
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
import { studentPage, studentRemove, studentResetPwd, studentSave, studentUpdate } from '@/api/user'

const crud = ref()
const { confirm, confirmDelete } = useConfirm()

const columns = [
  { prop: 'studentNo', label: '学号', width: 120 },
  { prop: 'name', label: '姓名', width: 120 },
  { prop: 'gender', label: '性别', width: 70 },
  { prop: 'college', label: '学院', width: 140 },
  { prop: 'major', label: '专业', width: 130 },
  { prop: 'className', label: '班级', width: 110 },
  { prop: 'phone', label: '手机号', width: 130 },
  { prop: 'status', label: '状态', width: 80, type: 'switch' }
]

const fields = [
  { prop: 'username', label: '登录账号', required: true, span: 12 },
  { prop: 'studentNo', label: '学号', required: true, span: 12 },
  { prop: 'name', label: '姓名', required: true, span: 12 },
  {
    prop: 'gender',
    label: '性别',
    type: 'radio',
    span: 12,
    options: [
      { label: '男', value: '男' },
      { label: '女', value: '女' }
    ]
  },
  { prop: 'birthday', label: '出生日期', type: 'date', span: 12 },
  { prop: 'phone', label: '手机号', span: 12 },
  { prop: 'email', label: '邮箱', span: 12 },
  { prop: 'bloodType', label: '血型', span: 12 },
  { prop: 'college', label: '学院', span: 12 },
  { prop: 'major', label: '专业', span: 12 },
  { prop: 'className', label: '班级', span: 12 },
  { prop: 'height', label: '身高(cm)', type: 'number', precision: 1, span: 12 },
  { prop: 'weight', label: '体重(kg)', type: 'number', precision: 1, span: 12 },
  { prop: 'status', label: '状态', type: 'switch', activeText: '在读', inactiveText: '离校', span: 12 }
]

const api = { page: studentPage, save: studentSave, update: studentUpdate, remove: studentRemove }

async function resetPwd(row) {
  const ok = await confirm(`确定将「${row.name}」的登录密码重置为 123456 吗？`, {
    title: '重置密码',
    confirmText: '重置'
  })
  if (!ok) return
  try {
    await studentResetPwd(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch {
    // 错误提示已统一处理
  }
}

async function remove(row) {
  const ok = await confirmDelete(row.name, {
    message: `删除「${row.name}」后，其健康档案与问诊记录将无法关联，确定继续吗？`
  })
  if (!ok) return
  try {
    await studentRemove(row.id)
    ElMessage.success('删除成功')
    crud.value.load()
  } catch {
    // 错误提示已统一处理
  }
}
</script>
