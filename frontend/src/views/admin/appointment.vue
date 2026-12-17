<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">体检预约管理</div>
          <div class="page-subtitle">学生提交预约后由管理员或医生审核，审核通过后按日期到院体检</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <div class="search-bar">
        <el-input
          v-model="query.keyword"
          placeholder="输入学生姓名 / 学号搜索"
          clearable
          style="width: 220px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="search">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="studentName" label="学生" width="90" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="college" label="学院" width="130" show-overflow-tooltip />
        <el-table-column prop="checkupTypeName" label="体检类型" min-width="140" show-overflow-tooltip />
        <el-table-column prop="hospitalName" label="医院" min-width="160" show-overflow-tooltip />
        <el-table-column prop="appointmentDate" label="预约日期" width="120" />
        <el-table-column prop="timeSlot" label="时段" width="120" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="学生备注" min-width="140" show-overflow-tooltip />
        <el-table-column prop="auditRemark" label="审核意见" min-width="140" show-overflow-tooltip />
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 0" link type="primary" @click="openAudit(row)">审核</el-button>
            <el-button v-if="row.status === 1" link type="success" @click="complete(row)">完成</el-button>
            <el-button v-if="row.status !== 4 && row.status !== 3" link type="warning" @click="cancel(row)">
              取消
            </el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData"
          @current-change="loadData"
        />
      </div>
    </div>

    <el-dialog v-model="auditVisible" title="审核体检预约" width="480px">
      <el-descriptions :column="1" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="学生">{{ current.studentName }}（{{ current.studentNo }}）</el-descriptions-item>
        <el-descriptions-item label="套餐">{{ current.checkupTypeName }}</el-descriptions-item>
        <el-descriptions-item label="预约时间">
          {{ current.appointmentDate }} {{ current.timeSlot }}
        </el-descriptions-item>
      </el-descriptions>
      <el-form :model="auditForm" label-width="90px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.status">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="2">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input v-model="auditForm.auditRemark" type="textarea" :rows="3" placeholder="可填写体检注意事项" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAudit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { appointmentAudit, appointmentCancel, appointmentPage, appointmentRemove } from '@/api/service'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: null })
const auditVisible = ref(false)
const current = ref({})
const auditForm = reactive({ id: null, status: 1, auditRemark: '' })

const statusOptions = [
  { label: '待审核', value: 0 },
  { label: '已通过', value: 1 },
  { label: '已驳回', value: 2 },
  { label: '已完成', value: 3 },
  { label: '已取消', value: 4 }
]

function statusTag(status) {
  return ['warning', 'success', 'danger', 'info', 'info'][status] || 'info'
}

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.status !== null && query.status !== '') params.status = query.status
    const res = await appointmentPage(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadData()
}

function openAudit(row) {
  current.value = row
  auditForm.id = row.id
  auditForm.status = 1
  auditForm.auditRemark = ''
  auditVisible.value = true
}

async function submitAudit() {
  saving.value = true
  try {
    await appointmentAudit({ ...auditForm })
    ElMessage.success('审核完成')
    auditVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function complete(row) {
  await appointmentAudit({ id: row.id, status: 3, auditRemark: '体检已完成' })
  ElMessage.success('已标记为完成')
  loadData()
}

async function cancel(row) {
  await ElMessageBox.confirm('确定取消该预约吗？', '提示', { type: 'warning' })
  await appointmentCancel(row.id)
  ElMessage.success('已取消')
  loadData()
}

async function remove(row) {
  await ElMessageBox.confirm('删除后不可恢复，确定继续吗？', '提示', { type: 'warning' })
  await appointmentRemove(row.id)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>
