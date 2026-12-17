<template>
  <CrudView
    title="健康档案管理"
    subtitle="录入学生体检数据后，系统按 BMI、血压、心率、血糖、视力五项自动生成健康评级"
    :columns="columns"
    :fields="fields"
    :api="api"
    :defaults="{ checkupDate: today }"
    keyword-placeholder="输入学生姓名 / 学号搜索"
    dialog-width="780px"
    :action-width="200"
    ref="crud"
  >
    <template #actions="{ row }">
      <el-button link type="primary" @click="crud.openEdit(row)">编辑</el-button>
      <el-button link type="success" @click="regenerate(row)">重算评级</el-button>
      <el-button link type="danger" @click="remove(row)">删除</el-button>
    </template>
  </CrudView>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import CrudView from '@/components/CrudView.vue'
import { useConfirm } from '@/composables/useConfirm'
import { recordPage, recordRegenerate, recordRemove, recordSave, recordUpdate } from '@/api/health'
import { studentPage } from '@/api/user'
import { hospitalList } from '@/api/basic'

const crud = ref()
const { confirm, confirmDelete } = useConfirm()
const studentOptions = ref([])
const hospitalOptions = ref([])
const today = new Date().toISOString().slice(0, 10)

const columns = [
  { prop: 'studentName', label: '学生', width: 90 },
  { prop: 'studentNo', label: '学号', width: 110 },
  { prop: 'college', label: '学院', width: 130, tooltip: true },
  { prop: 'checkupDate', label: '体检日期', width: 115 },
  { prop: 'height', label: '身高', width: 80 },
  { prop: 'weight', label: '体重', width: 80 },
  { prop: 'bmi', label: 'BMI', width: 80 },
  { prop: 'bloodPressure', label: '血压', width: 95 },
  { prop: 'heartRate', label: '心率', width: 80 },
  { prop: 'bloodSugar', label: '血糖', width: 80 },
  {
    prop: 'ratingLevel',
    label: '评级',
    width: 80,
    type: 'option',
    options: [
      { label: 'A 优秀', value: 'A', type: 'success' },
      { label: 'B 良好', value: 'B', type: 'primary' },
      { label: 'C 一般', value: 'C', type: 'warning' },
      { label: 'D 需关注', value: 'D', type: 'danger' }
    ]
  },
  { prop: 'hospitalName', label: '体检医院', minWidth: 150, tooltip: true }
]

const fields = [
  { prop: 'studentId', label: '学生', type: 'select', options: studentOptions, required: true, span: 12 },
  { prop: 'checkupDate', label: '体检日期', type: 'date', required: true, span: 12 },
  { prop: 'hospitalId', label: '体检医院', type: 'select', options: hospitalOptions, span: 12 },
  { prop: 'height', label: '身高(cm)', type: 'number', precision: 1, min: 100, max: 220, span: 12 },
  { prop: 'weight', label: '体重(kg)', type: 'number', precision: 1, min: 25, max: 200, span: 12 },
  { prop: 'bloodPressure', label: '血压', placeholder: '如 120/80', span: 12 },
  { prop: 'heartRate', label: '心率(次/分)', type: 'number', min: 30, max: 200, span: 12 },
  { prop: 'bloodSugar', label: '血糖(mmol/L)', type: 'number', precision: 1, min: 1, max: 30, span: 12 },
  { prop: 'visionLeft', label: '左眼视力', type: 'number', precision: 1, min: 3, max: 5.3, step: 0.1, span: 12 },
  { prop: 'visionRight', label: '右眼视力', type: 'number', precision: 1, min: 3, max: 5.3, step: 0.1, span: 12 },
  { prop: 'allergy', label: '过敏史', span: 12, placeholder: '无则填「无」' },
  { prop: 'medicalHistory', label: '既往病史', span: 12, placeholder: '无则填「无」' },
  { prop: 'remark', label: '备注', type: 'textarea' }
]

const api = { page: recordPage, save: recordSave, update: recordUpdate, remove: recordRemove }

async function regenerate(row) {
  const ok = await confirm(`重新计算「${row.studentName}」${row.checkupDate} 的体检评级？`, {
    title: '重新计算评级',
    type: 'info',
    confirmText: '重新计算'
  })
  if (!ok) return
  try {
    await recordRegenerate(row.id)
    ElMessage.success('评级已重新计算')
    crud.value.load()
  } catch {
    // 错误提示已统一处理
  }
}

async function remove(row) {
  const ok = await confirmDelete(`${row.studentName} ${row.checkupDate}`, {
    message: `删除「${row.studentName}」${row.checkupDate} 的体检记录将同时删除对应评级，确定继续吗？`
  })
  if (!ok) return
  try {
    await recordRemove(row.id)
    ElMessage.success('删除成功')
    crud.value.load()
  } catch {
    // 错误提示已统一处理
  }
}

onMounted(async () => {
  const [students, hospitals] = await Promise.all([
    studentPage({ pageNum: 1, pageSize: 200 }),
    hospitalList()
  ])
  studentOptions.value = (students.data?.records || []).map((item) => ({
    label: `${item.name}（${item.studentNo}）`,
    value: item.id
  }))
  hospitalOptions.value = (hospitals.data || []).map((item) => ({ label: item.name, value: item.id }))
})
</script>
