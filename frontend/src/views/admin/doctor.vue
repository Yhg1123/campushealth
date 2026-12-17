<template>
  <CrudView
    title="医生信息"
    subtitle="维护校医院及合作医院医生账号，医生登录后可处理问诊与问卷审核"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ status: 1, gender: '男' }"
    keyword-placeholder="输入姓名 / 账号 / 科室搜索"
    show-status-filter
    status-on-text="在职"
    status-off-text="停诊"
    dialog-width="720px"
    :action-width="190"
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
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import CrudView from '@/components/CrudView.vue'
import { useConfirm } from '@/composables/useConfirm'
import { hospitalList, doctorPage, doctorRemove, doctorResetPwd, doctorSave, doctorUpdate } from '@/api/basic'

const crud = ref()
const hospitalOptions = ref([])
const { confirm, confirmDelete } = useConfirm()

const columns = [
  { prop: 'name', label: '姓名', width: 110 },
  { prop: 'username', label: '登录账号', width: 120 },
  { prop: 'gender', label: '性别', width: 70 },
  { prop: 'title', label: '职称', width: 120 },
  { prop: 'department', label: '科室', width: 110 },
  { prop: 'hospitalName', label: '所属医院', minWidth: 160 },
  { prop: 'phone', label: '手机号', width: 130 },
  { prop: 'status', label: '状态', width: 80, type: 'switch' }
]

const fields = [
  { prop: 'username', label: '登录账号', required: true, span: 12 },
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
  {
    prop: 'title',
    label: '职称',
    type: 'select',
    span: 12,
    options: [
      { label: '主任医师', value: '主任医师' },
      { label: '副主任医师', value: '副主任医师' },
      { label: '主治医师', value: '主治医师' },
      { label: '住院医师', value: '住院医师' }
    ]
  },
  { prop: 'department', label: '科室', span: 12 },
  { prop: 'hospitalId', label: '所属医院', type: 'select', options: hospitalOptions, span: 12 },
  { prop: 'phone', label: '手机号', span: 12 },
  { prop: 'email', label: '邮箱', span: 12 },
  { prop: 'introduction', label: '擅长领域', type: 'textarea' },
  { prop: 'status', label: '状态', type: 'switch', activeText: '在职', inactiveText: '停诊', span: 12 }
]

const api = { page: doctorPage, save: doctorSave, update: doctorUpdate, remove: doctorRemove }

async function resetPwd(row) {
  const ok = await confirm(`确定将「${row.name}」的登录密码重置为 123456 吗？`, {
    title: '重置密码',
    confirmText: '重置'
  })
  if (!ok) return
  try {
    await doctorResetPwd(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch {
    // 错误提示已统一处理
  }
}

async function remove(row) {
  const ok = await confirmDelete(row.name, {
    message: `删除医生「${row.name}」后，其历史问诊记录将保留但无法再登录，确定继续吗？`
  })
  if (!ok) return
  try {
    await doctorRemove(row.id)
    ElMessage.success('删除成功')
    crud.value.load()
  } catch {
    // 错误提示已统一处理
  }
}

onMounted(async () => {
  const res = await hospitalList()
  hospitalOptions.value = (res.data || []).map((item) => ({ label: item.name, value: item.id }))
})
</script>
