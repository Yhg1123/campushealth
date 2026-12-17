<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">我的健康档案</div>
          <div class="page-subtitle">档案由校医院或体检中心录入，可查看历次体检指标与健康评级</div>
        </div>
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
      </div>

      <el-empty v-if="!list.length" description="暂无体检档案，可先预约一次体检" />

      <el-timeline v-else>
        <el-timeline-item
          v-for="item in list"
          :key="item.id"
          :timestamp="item.checkupDate"
          placement="top"
          :color="levelColor(item.ratingLevel)"
        >
          <div class="record-card">
            <div class="record-head">
              <div>
                <span class="record-title">{{ item.hospitalName || '校医院' }}</span>
                <el-tag
                  v-if="item.ratingLevel"
                  :type="levelTagType(item.ratingLevel)"
                  size="small"
                  effect="dark"
                  style="margin-left: 10px"
                >
                  评级 {{ item.ratingLevel }} · {{ item.ratingScore }} 分
                </el-tag>
              </div>
              <el-button link type="primary" @click="openDetail(item)">查看详情</el-button>
            </div>
            <div class="metric-grid">
              <div class="metric">
                <div class="metric-value">{{ item.bmi ?? '-' }}</div>
                <div class="metric-label">BMI</div>
              </div>
              <div class="metric">
                <div class="metric-value">{{ item.bloodPressure || '-' }}</div>
                <div class="metric-label">血压</div>
              </div>
              <div class="metric">
                <div class="metric-value">{{ item.heartRate ?? '-' }}</div>
                <div class="metric-label">心率</div>
              </div>
              <div class="metric">
                <div class="metric-value">{{ item.bloodSugar ?? '-' }}</div>
                <div class="metric-label">血糖</div>
              </div>
              <div class="metric">
                <div class="metric-value">{{ item.visionLeft ?? '-' }}/{{ item.visionRight ?? '-' }}</div>
                <div class="metric-label">视力</div>
              </div>
              <div class="metric">
                <div class="metric-value">{{ item.height ?? '-' }}/{{ item.weight ?? '-' }}</div>
                <div class="metric-label">身高/体重</div>
              </div>
            </div>
          </div>
        </el-timeline-item>
      </el-timeline>
    </div>

    <el-dialog v-model="detailVisible" title="体检详情" width="600px">
      <template v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="体检日期">{{ current.checkupDate }}</el-descriptions-item>
          <el-descriptions-item label="体检医院">{{ current.hospitalName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="身高">{{ current.height ?? '-' }} cm</el-descriptions-item>
          <el-descriptions-item label="体重">{{ current.weight ?? '-' }} kg</el-descriptions-item>
          <el-descriptions-item label="BMI">{{ current.bmi ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="血压">{{ current.bloodPressure || '-' }}</el-descriptions-item>
          <el-descriptions-item label="心率">{{ current.heartRate ?? '-' }} 次/分</el-descriptions-item>
          <el-descriptions-item label="血糖">{{ current.bloodSugar ?? '-' }} mmol/L</el-descriptions-item>
          <el-descriptions-item label="左眼视力">{{ current.visionLeft ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="右眼视力">{{ current.visionRight ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="过敏史">{{ current.allergy || '无' }}</el-descriptions-item>
          <el-descriptions-item label="既往病史">{{ current.medicalHistory || '无' }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ current.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
        <div v-if="rating" class="rating-box">
          <div class="rating-head">
            <span class="rating-level">{{ rating.level }} {{ rating.score }} 分</span>
            <span class="rating-time">{{ rating.createTime }}</span>
          </div>
          <p class="rating-text">{{ rating.suggestion }}</p>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { myRatings, myRecords } from '@/api/health'

const list = ref([])
const detailVisible = ref(false)
const current = ref(null)
const rating = ref(null)

function levelColor(level) {
  return { A: '#67c23a', B: '#409eff', C: '#e6a23c', D: '#f56c6c' }[level] || '#c0c4cc'
}

function levelTagType(level) {
  return { A: 'success', B: 'primary', C: 'warning', D: 'danger' }[level] || 'info'
}

async function loadData() {
  const res = await myRecords()
  list.value = res.data || []
}

async function openDetail(item) {
  current.value = item
  rating.value = null
  detailVisible.value = true
  const res = await myRatings({ pageNum: 1, pageSize: 50 })
  rating.value = (res.data?.records || []).find((r) => r.recordId === item.id) || null
}

onMounted(loadData)
</script>

<style scoped>
.record-card {
  background: #f7f9fc;
  border-radius: 10px;
  padding: 14px 16px;
}

.record-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.record-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 10px;
}

.metric {
  background: #fff;
  border-radius: 8px;
  padding: 10px 6px;
  text-align: center;
}

.metric-value {
  font-size: 15px;
  font-weight: 700;
  color: #1d4e89;
}

.metric-label {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.rating-box {
  margin-top: 16px;
  background: #f0f9eb;
  border-radius: 10px;
  padding: 12px 14px;
}

.rating-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.rating-level {
  color: #529b2e;
  font-weight: 600;
}

.rating-time {
  font-size: 12px;
  color: #909399;
}

.rating-text {
  font-size: 13px;
  color: #5a6c7d;
  line-height: 1.8;
  margin: 8px 0 0;
}

@media (max-width: 900px) {
  .metric-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}
</style>
