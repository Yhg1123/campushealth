<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">健康问诊</div>
          <div class="page-subtitle">描述症状后可选择医生，也可以不指定由校医院统一分配</div>
        </div>
        <el-button type="primary" :icon="Plus" @click="openCreate">发起问诊</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="title" label="问诊标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="content" label="症状描述" min-width="240" show-overflow-tooltip />
        <el-table-column prop="severity" label="程度" width="80">
          <template #default="{ row }">
            <el-tag :type="severityType(row.severity)" size="small">{{ row.severity }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="doctorName" label="接诊医生" width="110">
          <template #default="{ row }">{{ row.doctorName || '待接诊' }}</template>
        </el-table-column>
        <el-table-column prop="statusText" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="['warning', 'primary', 'success', 'info'][row.status]" size="small">
              {{ row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看详情</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="createVisible" title="发起健康问诊" width="600px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="问诊标题" prop="title">
          <el-input v-model="form.title" placeholder="用一句话描述主要不适，如：持续咳嗽三天" />
        </el-form-item>
        <el-form-item label="指定医生">
          <el-select v-model="form.doctorId" placeholder="不选择则由校医院分配" clearable style="width: 100%">
            <el-option
              v-for="item in doctors"
              :key="item.id"
              :label="`${item.name} ${item.title || ''} · ${item.department || ''}`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="严重程度">
          <el-radio-group v-model="form.severity">
            <el-radio value="普通">普通</el-radio>
            <el-radio value="较重">较重</el-radio>
            <el-radio value="紧急">紧急</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="症状描述" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="5"
            placeholder="请描述症状出现时间、部位、伴随症状、是否服药等，便于医生判断"
          />
        </el-form-item>
      </el-form>
      <el-alert
        type="warning"
        :closable="false"
        title="如有高热、呼吸困难、剧烈疼痛等情况，请立即前往校医院就诊或拨打急诊电话。"
      />
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交问诊</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="问诊详情" size="520px">
      <template v-if="detail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="标题">{{ detail.title }}</el-descriptions-item>
          <el-descriptions-item label="接诊医生">{{ detail.doctorName || '待接诊' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.statusText }}</el-descriptions-item>
          <el-descriptions-item label="诊断结论">{{ detail.diagnosis || '医生尚未给出结论' }}</el-descriptions-item>
        </el-descriptions>
        <div class="page-title" style="font-size: 15px; margin: 18px 0 10px">问诊沟通记录</div>
        <div class="chat-list">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="chat-item"
            :class="{ right: msg.senderType === 'STUDENT' }"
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
import { Plus } from '@element-plus/icons-vue'
import { doctorList } from '@/api/basic'
import { consultationCreate, consultationDetail, consultationPage, consultationRemove } from '@/api/service'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const doctors = ref([])
const createVisible = ref(false)
const detailVisible = ref(false)
const detail = ref(null)
const messages = ref([])
const formRef = ref()
const form = reactive({ title: '', content: '', doctorId: null, severity: '普通' })

const rules = {
  title: [{ required: true, message: '请填写问诊标题', trigger: 'blur' }],
  content: [{ required: true, message: '请描述症状', trigger: 'blur' }]
}

function severityType(severity) {
  if (severity === '紧急') return 'danger'
  if (severity === '较重') return 'warning'
  return 'info'
}

async function loadData() {
  loading.value = true
  try {
    const res = await consultationPage({ pageNum: 1, pageSize: 50 })
    list.value = res.data?.records || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.title = ''
  form.content = ''
  form.doctorId = null
  form.severity = '普通'
  createVisible.value = true
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    await consultationCreate({ ...form })
    ElMessage.success('问诊已提交')
    createVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  const res = await consultationDetail(row.id)
  detail.value = res.data.consultation
  messages.value = res.data.messages || []
  detailVisible.value = true
}

async function remove(row) {
  await ElMessageBox.confirm('删除后问诊记录与沟通内容将一并删除，确定继续吗？', '提示', {
    type: 'warning'
  })
  await consultationRemove(row.id)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(async () => {
  const res = await doctorList()
  doctors.value = res.data || []
  loadData()
})
</script>
