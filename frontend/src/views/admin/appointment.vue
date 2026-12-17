<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">体检预约管理</div>
          <div class="page-subtitle">学生提交预约后由管理员或医生审核，审核通过后按日期到院体检</div>
        </div>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <SearchToolbar
        v-model:keyword="query.keyword"
        placeholder="输入学生姓名 / 学号搜索"
        :loading="loading"
        @search="search"
        @reset="reset"
      >
        <el-select v-model="query.status" placeholder="全部状态" clearable class="status-select" @change="search">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </SearchToolbar>

      <DataTable
        :loading="loading"
        :error="error"
        :row-count="list.length"
        :filtered="Boolean(query.keyword) || query.status !== null"
        empty-text="还没有体检预约记录"
        empty-hint="学生端提交预约后，记录会出现在这里等待审核。"
        @retry="load"
      >
        <el-table :data="list" stripe row-key="id">
          <el-table-column prop="studentName" label="学生" width="95" show-overflow-tooltip />
          <el-table-column prop="studentNo" label="学号" width="100" />
          <el-table-column prop="college" label="学院" width="105" show-overflow-tooltip />
          <el-table-column prop="checkupTypeName" label="体检类型" width="115" show-overflow-tooltip />
          <el-table-column prop="hospitalName" label="医院" width="125" show-overflow-tooltip />
          <el-table-column prop="appointmentDate" label="预约日期" width="110" />
          <el-table-column prop="timeSlot" label="时段" width="135" />
          <el-table-column prop="status" label="状态" width="80">
            <template #default="{ row }">
              <el-tag :type="statusTag(row.status)" size="small" effect="light" round>{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="学生备注" min-width="100" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="{ 'text-muted': !row.remark }">{{ row.remark || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" width="150" />
          <el-table-column label="操作" width="165" fixed="right">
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

        <template #footer>
          <PaginationBar
            v-model:page-num="query.pageNum"
            v-model:page-size="query.pageSize"
            :total="total"
            :loading="loading"
            @change="load"
          />
        </template>
      </DataTable>
    </div>

    <el-dialog v-model="auditVisible" title="审核体检预约" width="480px" align-center :close-on-click-modal="false">
      <el-descriptions :column="1" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="学生">{{ current.studentName }}（{{ current.studentNo }}）</el-descriptions-item>
        <el-descriptions-item label="套餐">{{ current.checkupTypeName }}</el-descriptions-item>
        <el-descriptions-item label="预约时间">
          {{ current.appointmentDate }} {{ current.timeSlot }}
        </el-descriptions-item>
      </el-descriptions>
      <el-form ref="auditFormRef" :model="auditForm" :rules="auditRules" label-width="90px">
        <el-form-item label="审核结果" prop="status">
          <el-radio-group v-model="auditForm.status">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="2">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见" prop="auditRemark">
          <el-input
            v-model="auditForm.auditRemark"
            type="textarea"
            :rows="3"
            maxlength="100"
            show-word-limit
            placeholder="通过时可填写体检注意事项，驳回时请说明原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAudit">{{ saving ? '提交中…' : '提交审核' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { appointmentAudit, appointmentCancel, appointmentPage, appointmentRemove } from '@/api/service'
import DataTable from '@/components/data/DataTable.vue'
import PaginationBar from '@/components/data/PaginationBar.vue'
import SearchToolbar from '@/components/data/SearchToolbar.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useTable } from '@/composables/useTable'

const statusOptions = [
  { label: '待审核', value: 0 },
  { label: '已通过', value: 1 },
  { label: '已驳回', value: 2 },
  { label: '已完成', value: 3 },
  { label: '已取消', value: 4 }
]

const { confirm, confirmDelete } = useConfirm()
const { loading, error, list, total, query, load, search, reset, afterRemove } = useTable({
  fetcher: appointmentPage,
  defaultQuery: { keyword: '', status: null }
})

const saving = ref(false)
const auditVisible = ref(false)
const auditFormRef = ref()
const current = ref({})
const auditForm = reactive({ id: null, status: 1, auditRemark: '' })

const auditRules = {
  status: [{ required: true, message: '请选择审核结果', trigger: 'change' }],
  auditRemark: [
    {
      validator: (rule, value, callback) => {
        if (auditForm.status === 2 && !String(value || '').trim()) {
          return callback(new Error('驳回时请填写驳回原因，便于学生修改后重新预约'))
        }
        return callback()
      },
      trigger: 'blur'
    }
  ]
}

function statusTag(status) {
  return ['warning', 'success', 'danger', 'info', 'info'][status] || 'info'
}

function openAudit(row) {
  current.value = row
  auditForm.id = row.id
  auditForm.status = 1
  auditForm.auditRemark = ''
  auditVisible.value = true
}

async function submitAudit() {
  try {
    await auditFormRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    await appointmentAudit({ ...auditForm })
    ElMessage.success(auditForm.status === 1 ? '已通过审核' : '已驳回该预约')
    auditVisible.value = false
    load()
  } catch {
    // 错误提示已统一处理
  } finally {
    saving.value = false
  }
}

async function complete(row) {
  const ok = await confirm(`确认「${row.studentName}」的体检已完成吗？完成后状态不可再修改。`, {
    title: '完成体检',
    confirmText: '确认完成'
  })
  if (!ok) return
  try {
    await appointmentAudit({ id: row.id, status: 3, auditRemark: '体检已完成' })
    ElMessage.success('已标记为完成')
    load()
  } catch {
    // 已提示
  }
}

async function cancel(row) {
  const ok = await confirm(`确定取消「${row.studentName}」的预约吗？`, {
    title: '取消预约',
    confirmText: '取消预约',
    cancelText: '再想想',
    danger: true
  })
  if (!ok) return
  try {
    await appointmentCancel(row.id)
    ElMessage.success('预约已取消')
    load()
  } catch {
    // 已提示
  }
}

async function remove(row) {
  const ok = await confirmDelete(`${row.studentName} ${row.appointmentDate} 的预约`)
  if (!ok) return
  try {
    await appointmentRemove(row.id)
    ElMessage.success('删除成功')
    afterRemove(1)
  } catch {
    // 已提示
  }
}
</script>

<style scoped>
.status-select {
  width: 150px;
}

@media (max-width: 900px) {
  .status-select {
    width: 100%;
  }
}
</style>
