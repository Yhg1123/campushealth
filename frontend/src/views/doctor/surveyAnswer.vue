<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">问卷回答审核</div>
          <div class="page-subtitle">查看学生填写的健康问卷，给出点评或驳回，结果将同步给学生</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <div class="search-bar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="search">
          <el-option label="待审核" :value="0" />
          <el-option label="已通过" :value="1" />
          <el-option label="已驳回" :value="2" />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="输入学生姓名 / 学号搜索"
          clearable
          style="width: 230px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <el-table-column prop="studentName" label="学生" width="90" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="college" label="学院" width="140" show-overflow-tooltip />
        <el-table-column prop="questionnaireTitle" label="问卷" min-width="220" show-overflow-tooltip />
        <el-table-column prop="statusText" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="['warning', 'success', 'danger'][row.status] || 'info'" size="small">
              {{ row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="auditRemark" label="点评" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createTime" label="提交时间" width="170" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
            <el-button link type="warning" @click="openAudit(row)">审核</el-button>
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

    <el-drawer v-model="detailVisible" title="问卷回答详情" size="560px">
      <template v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="学生">{{ current.studentName }}</el-descriptions-item>
          <el-descriptions-item label="学号">{{ current.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="学院" :span="2">{{ current.college || '-' }}</el-descriptions-item>
          <el-descriptions-item label="问卷" :span="2">{{ current.questionnaireTitle }}</el-descriptions-item>
        </el-descriptions>
        <div class="answer-list">
          <div v-for="(item, index) in current.details" :key="index" class="answer-item">
            <div class="answer-question">{{ index + 1 }}. {{ item.title }}</div>
            <div class="answer-content">{{ item.answer || '未作答' }}</div>
          </div>
        </div>
        <el-alert
          v-if="current.auditRemark"
          type="success"
          :closable="false"
          :title="`已给出点评：${current.auditRemark}`"
        />
      </template>
    </el-drawer>

    <el-dialog v-model="auditVisible" title="审核问卷回答" width="500px">
      <el-form label-width="90px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.status">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="2">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="健康点评">
          <el-input
            v-model="auditForm.auditRemark"
            type="textarea"
            :rows="4"
            placeholder="根据学生填写的内容给出健康建议，如作息、运动、就医提示"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAudit">提交审核</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { surveyAnswerAudit, surveyAnswerPage } from '@/api/survey'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, status: null, keyword: '' })
const detailVisible = ref(false)
const auditVisible = ref(false)
const current = ref(null)
const auditForm = reactive({ id: null, status: 1, auditRemark: '' })

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.status !== null && query.status !== '') params.status = query.status
    if (query.keyword) params.keyword = query.keyword
    const res = await surveyAnswerPage(params)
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

function openDetail(row) {
  current.value = row
  detailVisible.value = true
}

function openAudit(row) {
  current.value = row
  auditForm.id = row.id
  auditForm.status = 1
  auditForm.auditRemark = row.auditRemark || ''
  auditVisible.value = true
}

async function submitAudit() {
  saving.value = true
  try {
    await surveyAnswerAudit({ ...auditForm })
    ElMessage.success('审核完成')
    auditVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.answer-list {
  margin: 14px 0;
  max-height: 420px;
  overflow-y: auto;
}

.answer-item {
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f9fc;
  margin-bottom: 10px;
}

.answer-question {
  font-size: 13.5px;
  color: #1f2d3d;
  font-weight: 500;
}

.answer-content {
  font-size: 13px;
  color: #409eff;
  margin-top: 6px;
  line-height: 1.7;
}
</style>
