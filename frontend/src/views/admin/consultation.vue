<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">健康问诊管理</div>
          <div class="page-subtitle">查看全校问诊记录与医生诊断结论</div>
        </div>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <SearchToolbar
        v-model:keyword="query.keyword"
        placeholder="输入问诊标题 / 症状关键字"
        :loading="loading"
        @search="search"
        @reset="reset"
      >
        <el-select v-model="query.status" placeholder="全部状态" clearable class="status-select" @change="search">
          <el-option label="待接诊" :value="0" />
          <el-option label="问诊中" :value="1" />
          <el-option label="已完成" :value="2" />
        </el-select>
      </SearchToolbar>

      <DataTable
        :loading="loading"
        :error="error"
        :row-count="list.length"
        :filtered="Boolean(query.keyword) || query.status !== null"
        empty-text="还没有问诊记录"
        empty-hint="学生在移动端发起问诊后，记录会出现在这里。"
        @retry="load"
      >
        <el-table :data="list" stripe row-key="id">
          <el-table-column prop="studentName" label="学生" width="90" />
          <el-table-column prop="studentNo" label="学号" width="110" />
          <el-table-column prop="title" label="问诊标题" min-width="180" show-overflow-tooltip />
          <el-table-column prop="content" label="症状描述" min-width="220" show-overflow-tooltip />
          <el-table-column prop="severity" label="程度" width="80">
            <template #default="{ row }">
              <el-tag :type="severityType(row.severity)" size="small" effect="light" round>{{ row.severity }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="doctorName" label="接诊医生" width="110">
            <template #default="{ row }">
              <span :class="{ 'text-muted': !row.doctorName }">{{ row.doctorName || '待分配' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="['warning', 'primary', 'success', 'info'][row.status]" size="small" effect="light" round>
                {{ row.statusText }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="diagnosis" label="诊断结论" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="{ 'text-muted': !row.diagnosis }">{{ row.diagnosis || '暂无' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" width="170" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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

    <el-drawer v-model="detailVisible" title="问诊详情" size="520px">
      <div v-if="detailLoading" class="drawer-loading">
        <el-skeleton :rows="6" animated />
      </div>
      <EmptyState
        v-else-if="!detail"
        type="error"
        title="详情加载失败"
        description="网络或服务异常，请关闭后重试。"
        action-text="重新加载"
        @action="reloadDetail"
      />
      <template v-else>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="学生">
            {{ detail.studentName }}（{{ detail.studentNo }}）
          </el-descriptions-item>
          <el-descriptions-item label="学院">{{ detail.college }}</el-descriptions-item>
          <el-descriptions-item label="标题">{{ detail.title }}</el-descriptions-item>
          <el-descriptions-item label="严重程度">
            <el-tag :type="severityType(detail.severity)" size="small" effect="light">{{ detail.severity }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="接诊医生">{{ detail.doctorName || '待分配' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.statusText }}</el-descriptions-item>
          <el-descriptions-item label="诊断结论">{{ detail.diagnosis || '暂无' }}</el-descriptions-item>
        </el-descriptions>

        <div class="page-title" style="font-size: 15px; margin: 18px 0 10px">问诊记录</div>
        <div v-if="messages.length" class="chat-list">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="chat-item"
            :class="{ right: msg.senderType === 'DOCTOR' }"
          >
            <el-avatar :size="32">{{ (msg.senderName || '?').slice(0, 1) }}</el-avatar>
            <div>
              <div class="chat-bubble">{{ msg.content }}</div>
              <div class="chat-meta">{{ msg.senderName }} · {{ msg.createTime }}</div>
            </div>
          </div>
        </div>
        <EmptyState v-else type="empty" compact title="暂无对话记录" description="学生尚未发送问诊内容。" />
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { consultationDetail, consultationPage, consultationRemove } from '@/api/service'
import DataTable from '@/components/data/DataTable.vue'
import EmptyState from '@/components/data/EmptyState.vue'
import PaginationBar from '@/components/data/PaginationBar.vue'
import SearchToolbar from '@/components/data/SearchToolbar.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useTable } from '@/composables/useTable'

const { confirmDelete } = useConfirm()
const { loading, error, list, total, query, load, search, reset, afterRemove } = useTable({
  fetcher: consultationPage,
  defaultQuery: { keyword: '', status: null }
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const messages = ref([])
const currentId = ref(null)

function severityType(severity) {
  if (severity === '紧急') return 'danger'
  if (severity === '较重') return 'warning'
  return 'info'
}

async function openDetail(row) {
  currentId.value = row.id
  detail.value = null
  messages.value = []
  detailVisible.value = true
  await reloadDetail()
}

async function reloadDetail() {
  if (!currentId.value) return
  detailLoading.value = true
  try {
    const res = await consultationDetail(currentId.value)
    detail.value = res.data.consultation
    messages.value = res.data.messages || []
  } catch {
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

async function remove(row) {
  const ok = await confirmDelete(`${row.studentName} 的问诊「${row.title}」`, {
    message: '删除问诊将同时删除聊天记录，且不可恢复，确定继续吗？'
  })
  if (!ok) return
  try {
    await consultationRemove(row.id)
    ElMessage.success('删除成功')
    afterRemove(1)
  } catch {
    // 错误提示已统一处理
  }
}
</script>

<style scoped>
.status-select {
  width: 150px;
}

.drawer-loading {
  padding: 8px 4px;
}

@media (max-width: 900px) {
  .status-select {
    width: 100%;
  }
}
</style>
