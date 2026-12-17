<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">健康问诊管理</div>
          <div class="page-subtitle">查看全校问诊记录与医生诊断结论</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <div class="search-bar">
        <el-input
          v-model="query.keyword"
          placeholder="输入问诊标题 / 症状关键字"
          clearable
          style="width: 240px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="search">
          <el-option label="待接诊" :value="0" />
          <el-option label="问诊中" :value="1" />
          <el-option label="已完成" :value="2" />
        </el-select>
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="studentName" label="学生" width="90" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="title" label="问诊标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="content" label="症状描述" min-width="220" show-overflow-tooltip />
        <el-table-column prop="severity" label="程度" width="80">
          <template #default="{ row }">
            <el-tag :type="severityType(row.severity)" size="small">{{ row.severity }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="doctorName" label="接诊医生" width="110">
          <template #default="{ row }">{{ row.doctorName || '待分配' }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="['warning', 'primary', 'success', 'info'][row.status]" size="small">
              {{ row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="diagnosis" label="诊断结论" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="问诊详情" size="520px">
      <template v-if="detail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="学生">
            {{ detail.studentName }}（{{ detail.studentNo }}）
          </el-descriptions-item>
          <el-descriptions-item label="学院">{{ detail.college }}</el-descriptions-item>
          <el-descriptions-item label="标题">{{ detail.title }}</el-descriptions-item>
          <el-descriptions-item label="严重程度">{{ detail.severity }}</el-descriptions-item>
          <el-descriptions-item label="接诊医生">{{ detail.doctorName || '待分配' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.statusText }}</el-descriptions-item>
          <el-descriptions-item label="诊断结论">{{ detail.diagnosis || '暂无' }}</el-descriptions-item>
        </el-descriptions>
        <div class="page-title" style="font-size: 15px; margin: 18px 0 10px">问诊记录</div>
        <div class="chat-list">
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
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { consultationDetail, consultationPage, consultationRemove } from '@/api/service'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: null })
const detailVisible = ref(false)
const detail = ref(null)
const messages = ref([])

function severityType(severity) {
  if (severity === '紧急') return 'danger'
  if (severity === '较重') return 'warning'
  return 'info'
}

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.status !== null && query.status !== '') params.status = query.status
    const res = await consultationPage(params)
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

async function openDetail(row) {
  const res = await consultationDetail(row.id)
  detail.value = res.data.consultation
  messages.value = res.data.messages || []
  detailVisible.value = true
}

async function remove(row) {
  await ElMessageBox.confirm('删除问诊将同时删除会话记录，确定继续吗？', '提示', { type: 'warning' })
  await consultationRemove(row.id)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>
