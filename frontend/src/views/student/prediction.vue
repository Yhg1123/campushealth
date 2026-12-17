<template>
  <div class="page-container">
    <el-row :gutter="16">
      <el-col :md="14" :sm="24">
        <div class="page-card">
          <div class="page-header">
            <div>
              <div class="page-title">症状自测与病情预测</div>
              <div class="page-subtitle">选择或输入症状，系统将匹配可能的病种并给出建议科室</div>
            </div>
          </div>

          <el-input
            v-model="symptoms"
            type="textarea"
            :rows="5"
            placeholder="例如：咳嗽、低热、咽痛三天，夜间加重"
          />
          <div class="quick-tags">
            <span class="tag-label">常见症状：</span>
            <el-tag
              v-for="tag in quickTags"
              :key="tag"
              class="tag-item"
              effect="plain"
              @click="appendTag(tag)"
            >
              {{ tag }}
            </el-tag>
          </div>
          <div class="action-row">
            <el-button type="primary" :loading="loading" :icon="FirstAidKit" @click="submit">
              开始预测
            </el-button>
            <el-button @click="reset">清空</el-button>
          </div>

          <el-alert
            type="warning"
            :closable="false"
            style="margin-top: 14px"
            title="预测结果基于症状关键词规则匹配，仅供健康参考，不能替代医生面诊。"
          />
        </div>
      </el-col>

      <el-col :md="10" :sm="24">
        <div class="page-card result-card">
          <div class="page-title">预测结果</div>
          <template v-if="result">
            <div class="result-head" :style="{ background: riskColor(result.riskLevel) }">
              <div class="result-disease">{{ result.diseaseName }}</div>
              <div class="result-prob">匹配度 {{ result.probability }}% · 风险 {{ result.riskLevel }}</div>
            </div>
            <el-descriptions :column="1" size="small" border style="margin-top: 14px">
              <el-descriptions-item label="建议科室">{{ result.department }}</el-descriptions-item>
              <el-descriptions-item label="健康建议">{{ result.suggestion }}</el-descriptions-item>
            </el-descriptions>
            <el-button type="primary" plain style="margin-top: 12px" @click="$router.push('/student/consultation')">
              向医生发起问诊
            </el-button>
          </template>
          <el-empty v-else description="输入症状后点击「开始预测」" :image-size="80" />
        </div>
      </el-col>
    </el-row>

    <div class="page-card" style="margin-top: 16px">
      <div class="page-header">
        <div>
          <div class="page-title">我的预测记录</div>
          <div class="page-subtitle">历史预测结果会保留在档案中，便于复诊时参考</div>
        </div>
      </div>
      <el-table :data="history" border stripe empty-text="暂无预测记录">
        <el-table-column prop="symptoms" label="症状描述" min-width="240" show-overflow-tooltip />
        <el-table-column prop="diseaseName" label="预测病种" min-width="160" show-overflow-tooltip />
        <el-table-column prop="probability" label="匹配度" width="100">
          <template #default="{ row }">{{ row.probability ?? 0 }}%</template>
        </el-table-column>
        <el-table-column prop="riskLevel" label="风险" width="90">
          <template #default="{ row }">
            <el-tag :type="riskTag(row.riskLevel)" size="small">{{ row.riskLevel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="department" label="建议科室" width="130" />
        <el-table-column prop="createTime" label="预测时间" width="170" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { FirstAidKit } from '@element-plus/icons-vue'
import { predict, predictionPage } from '@/api/health'

const symptoms = ref('')
const loading = ref(false)
const result = ref(null)
const history = ref([])

const quickTags = ['咳嗽', '发热', '咽痛', '头痛', '头晕', '腹泻', '腹痛', '乏力', '失眠', '视力下降', '颈痛', '皮疹']

function appendTag(tag) {
  symptoms.value = symptoms.value ? `${symptoms.value}、${tag}` : tag
}

function reset() {
  symptoms.value = ''
  result.value = null
}

function riskColor(level) {
  return (
    {
      高: 'linear-gradient(135deg, #f56c6c, #ff9a9e)',
      中: 'linear-gradient(135deg, #e6a23c, #f7d07a)',
      低: 'linear-gradient(135deg, #409eff, #79bbff)'
    }[level] || 'linear-gradient(135deg, #909399, #c0c4cc)'
  )
}

function riskTag(level) {
  return { 高: 'danger', 中: 'warning', 低: 'info' }[level] || 'info'
}

async function submit() {
  if (!symptoms.value.trim()) {
    ElMessage.warning('请先描述您的症状')
    return
  }
  loading.value = true
  try {
    const res = await predict(symptoms.value)
    result.value = res.data
    loadHistory()
  } finally {
    loading.value = false
  }
}

async function loadHistory() {
  const res = await predictionPage({ pageNum: 1, pageSize: 10 })
  history.value = res.data?.records || []
}

onMounted(loadHistory)
</script>

<style scoped>
.quick-tags {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.tag-label {
  font-size: 13px;
  color: #909399;
}

.tag-item {
  cursor: pointer;
}

.action-row {
  margin-top: 16px;
  display: flex;
  gap: 10px;
}

.result-head {
  border-radius: 10px;
  padding: 18px 16px;
  color: #fff;
  margin-top: 12px;
}

.result-disease {
  font-size: 20px;
  font-weight: 700;
}

.result-prob {
  font-size: 13px;
  opacity: 0.9;
  margin-top: 6px;
}
</style>
