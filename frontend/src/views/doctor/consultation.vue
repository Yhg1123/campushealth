<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">病历问诊工作台</div>
          <div class="page-subtitle">接诊学生问诊，回复病情解读并保存诊断结论作为病历</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <el-radio-group v-model="activeTab" style="margin-bottom: 16px" @change="loadData">
        <el-radio-button value="pending">待接诊 ({{ counts.pending }})</el-radio-button>
        <el-radio-button value="mine">我的问诊 ({{ counts.mine }})</el-radio-button>
        <el-radio-button value="done">已完成</el-radio-button>
      </el-radio-group>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="studentName" label="学生" width="90" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="college" label="学院" width="130" show-overflow-tooltip />
        <el-table-column prop="title" label="问诊标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="content" label="症状描述" min-width="220" show-overflow-tooltip />
        <el-table-column prop="severity" label="程度" width="80">
          <template #default="{ row }">
            <el-tag :type="severityType(row.severity)" size="small">{{ row.severity }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="statusText" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="['warning', 'primary', 'success', 'info'][row.status]" size="small">
              {{ row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 0" link type="primary" @click="accept(row)">接诊</el-button>
            <el-button link type="success" @click="openChat(row)">病历问诊</el-button>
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

    <el-drawer v-model="chatVisible" title="病历问诊" size="600px">
      <template v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="学生">
            {{ detail.studentName }}（{{ detail.studentNo }}）
          </el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.statusText }}</el-descriptions-item>
          <el-descriptions-item label="标题" :span="2">{{ detail.title }}</el-descriptions-item>
        </el-descriptions>

        <div class="chat-list" style="margin-top: 14px">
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

        <div v-if="detail.status !== 2" class="reply-box">
          <el-input
            v-model="reply"
            type="textarea"
            :rows="3"
            placeholder="请输入回复内容，可询问补充信息或给出诊疗建议"
          />
          <el-input
            v-model="diagnosis"
            type="textarea"
            :rows="2"
            placeholder="诊断结论（填写后将作为病历保存）"
            style="margin-top: 10px"
          />
          <div class="reply-actions">
            <el-button type="primary" :loading="sending" @click="sendReply">发送回复</el-button>
            <el-button type="success" plain :loading="finishing" @click="finish">结束问诊</el-button>
          </div>
        </div>
        <el-alert
          v-else
          type="success"
          :closable="false"
          style="margin-top: 12px"
          :title="`本次问诊已结束，诊断结论：${detail.diagnosis || '未填写'}`"
        />
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  consultationAccept,
  consultationDetail,
  consultationFinish,
  consultationPage,
  consultationReply
} from '@/api/service'
import { getUser } from '@/utils/auth'

const user = getUser()
const loading = ref(false)
const sending = ref(false)
const finishing = ref(false)
const activeTab = ref('pending')
const list = ref([])
const total = ref(0)
const counts = reactive({ pending: 0, mine: 0 })
const query = reactive({ pageNum: 1, pageSize: 10 })
const chatVisible = ref(false)
const detail = ref(null)
const messages = ref([])
const reply = ref('')
const diagnosis = ref('')

function severityType(severity) {
  if (severity === '紧急') return 'danger'
  if (severity === '较重') return 'warning'
  return 'info'
}

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (activeTab.value === 'pending') {
      params.status = 0
    } else if (activeTab.value === 'mine') {
      params.doctorId = user?.id
      params.status = 1
    } else {
      params.status = 2
    }
    const res = await consultationPage(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0

    const [pendingRes, mineRes] = await Promise.all([
      consultationPage({ pageNum: 1, pageSize: 1, status: 0 }),
      consultationPage({ pageNum: 1, pageSize: 1, status: 1, doctorId: user?.id })
    ])
    counts.pending = pendingRes.data?.total || 0
    counts.mine = mineRes.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function accept(row) {
  await ElMessageBox.confirm('确认接诊该问诊吗？接诊后将进入你的问诊列表。', '提示', { type: 'info' })
  await consultationAccept(row.id)
  ElMessage.success('已接诊')
  loadData()
  openChat(row)
}

async function openChat(row) {
  const res = await consultationDetail(row.id)
  detail.value = res.data.consultation
  messages.value = res.data.messages || []
  reply.value = ''
  diagnosis.value = res.data.consultation?.diagnosis || ''
  chatVisible.value = true
}

async function sendReply() {
  if (!reply.value.trim()) {
    ElMessage.warning('请输入回复内容')
    return
  }
  sending.value = true
  try {
    await consultationReply({
      id: detail.value.id,
      replyContent: reply.value,
      diagnosis: diagnosis.value
    })
    ElMessage.success('回复已发送')
    reply.value = ''
    const res = await consultationDetail(detail.value.id)
    detail.value = res.data.consultation
    messages.value = res.data.messages || []
    loadData()
  } finally {
    sending.value = false
  }
}

async function finish() {
  if (!diagnosis.value.trim()) {
    ElMessage.warning('结束问诊前请填写诊断结论')
    return
  }
  await ElMessageBox.confirm('结束后学生将无法继续追问，确定结束吗？', '提示', { type: 'warning' })
  finishing.value = true
  try {
    await consultationFinish(detail.value.id, diagnosis.value)
    ElMessage.success('问诊已结束')
    chatVisible.value = false
    loadData()
  } finally {
    finishing.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.reply-box {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed #e4e7ed;
}

.reply-actions {
  margin-top: 12px;
  display: flex;
  gap: 10px;
}

.chat-list {
  height: 320px;
}
</style>
